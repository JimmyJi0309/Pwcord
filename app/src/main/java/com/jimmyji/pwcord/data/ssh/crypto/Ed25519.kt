package com.jimmyji.pwcord.data.ssh.crypto

import java.math.BigInteger
import java.security.MessageDigest

/**
 * 纯 JVM 的 Ed25519（RFC 8032）签名与验签实现。
 *
 * 为什么需要它：
 * - mwiede/JSch 的 Ed25519 实现放在 multi-release JAR 的 `META-INF/versions/15` 里，
 *   依赖 JDK 15+ 的 EdDSA JCE；Android 运行时不加载 multi-release 版本，因此不可用；
 * - 规格明确禁止在 Android 上引入 BouncyCastle；
 * - 因此本项目自带一个只依赖 `java.security.MessageDigest` 与 `BigInteger` 的 RFC 8032 实现，
 *   通过 `JSch.setConfig("ssh-ed25519", Ed25519Signature::class.java.name)` 注入。
 *
 * 说明：BigInteger 运算不是常量时间。这里的签名只在本机对上用户自己的服务器使用，
 * 不存在远端可观测的共享密钥时间侧信道；如有更高要求可替换为常量时间实现。
 */
internal object Ed25519 {

    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))

    // 注意：Android 的 java.math.BigInteger 没有 Java 9 新增的 TWO 常量，必须用 valueOf(2)。
    private val TWO: BigInteger = BigInteger.valueOf(2)

    private val L: BigInteger =
        BigInteger.ONE.shiftLeft(252).add(BigInteger("27742317777372353535851937790883648493"))

    /** d = -121665 / 121666 mod p */
    private val D: BigInteger =
        BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P)

    private val D2: BigInteger = D.shiftLeft(1).mod(P)

    /** sqrt(-1) mod p */
    private val SQRT_M1: BigInteger =
        TWO.modPow(P.subtract(BigInteger.ONE).shiftRight(2), P)

    private val BASE: Point by lazy {
        // 基点 B：y = 4/5 mod p，x 取偶数（编码时符号位为 0）。
        val y = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)
        decodePoint(encodeY(y, sign = false)) ?: error("cannot build Ed25519 base point")
    }

    fun publicKey(seed: ByteArray): ByteArray {
        require(seed.size == 32) { "Ed25519 seed must be 32 bytes" }
        val hash = sha512(seed)
        val scalar = clamp(hash.copyOfRange(0, 32))
        return encodePoint(multiply(BASE, scalar))
    }

    fun sign(seed: ByteArray, message: ByteArray): ByteArray {
        require(seed.size == 32) { "Ed25519 seed must be 32 bytes" }
        val hash = sha512(seed)
        val scalar = clamp(hash.copyOfRange(0, 32))
        val publicKey = encodePoint(multiply(BASE, scalar))

        val nonce = reduce(sha512(hash.copyOfRange(32, 64), message))
        val r = encodePoint(multiply(BASE, nonce))
        val challenge = reduce(sha512(r, publicKey, message))
        val s = nonce.add(challenge.multiply(scalar)).mod(L)

        return r + toLittleEndian(s, 32)
    }

    fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKey.size != 32 || signature.size != 64) return false
        val a = decodePoint(publicKey) ?: return false
        val r = decodePoint(signature.copyOfRange(0, 32)) ?: return false
        val s = fromLittleEndian(signature, 32, 32)
        if (s >= L) return false

        val challenge = reduce(sha512(signature.copyOfRange(0, 32), publicKey, message))
        val left = multiply(BASE, s)
        val right = addPoints(r, multiply(a, challenge))
        return encodePoint(left).contentEquals(encodePoint(right))
    }

    // ---- Edwards25519 点运算（扩展坐标 X:Y:Z:T） ----

    private data class Point(
        val x: BigInteger,
        val y: BigInteger,
        val z: BigInteger,
        val t: BigInteger,
    )

    private val IDENTITY = Point(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)

    private fun addPoints(p: Point, q: Point): Point {
        val a = p.y.subtract(p.x).multiply(q.y.subtract(q.x)).mod(P)
        val b = p.y.add(p.x).multiply(q.y.add(q.x)).mod(P)
        val c = p.t.multiply(D2).multiply(q.t).mod(P)
        val d = p.z.multiply(TWO).multiply(q.z).mod(P)
        val e = b.subtract(a)
        val f = d.subtract(c)
        val g = d.add(c)
        val h = b.add(a)
        return Point(
            x = e.multiply(f).mod(P),
            y = g.multiply(h).mod(P),
            z = f.multiply(g).mod(P),
            t = e.multiply(h).mod(P),
        )
    }

    private fun multiply(base: Point, scalar: BigInteger): Point {
        var result = IDENTITY
        var addend = base
        var k = scalar
        while (k.signum() > 0) {
            if (k.testBit(0)) result = addPoints(result, addend)
            addend = addPoints(addend, addend)
            k = k.shiftRight(1)
        }
        return result
    }

    private fun encodePoint(point: Point): ByteArray {
        val zInverse = point.z.modInverse(P)
        val x = point.x.multiply(zInverse).mod(P)
        val y = point.y.multiply(zInverse).mod(P)
        return encodeY(y, x.testBit(0))
    }

    private fun encodeY(y: BigInteger, sign: Boolean): ByteArray {
        val bytes = toLittleEndian(y, 32)
        if (sign) {
            bytes[31] = (bytes[31].toInt() or 0x80).toByte()
        }
        return bytes
    }

    private fun decodePoint(encoded: ByteArray): Point? {
        if (encoded.size != 32) return null
        val copy = encoded.copyOf()
        val sign = (copy[31].toInt() and 0x80) != 0
        copy[31] = (copy[31].toInt() and 0x7F).toByte()

        val y = fromLittleEndian(copy, 0, 32)
        if (y >= P) return null

        val y2 = y.multiply(y).mod(P)
        val numerator = y2.subtract(BigInteger.ONE).mod(P)
        val denominator = D.multiply(y2).add(BigInteger.ONE).mod(P)
        val x2 = numerator.multiply(denominator.modInverse(P)).mod(P)
        var x = sqrt(x2) ?: return null

        if (x.signum() == 0 && sign) return null
        if (x.testBit(0) != sign) x = P.subtract(x).mod(P)

        // 曲线方程复核：-x^2 + y^2 = 1 + d*x^2*y^2
        val x2m = x.multiply(x).mod(P)
        val left = y2.subtract(x2m).mod(P)
        val right = BigInteger.ONE.add(D.multiply(x2m).multiply(y2)).mod(P)
        if (left != right) return null

        return Point(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    /** p ≡ 5 mod 8 时的模平方根。 */
    private fun sqrt(value: BigInteger): BigInteger? {
        val candidate = value.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P)
        val root = if (candidate.multiply(candidate).mod(P) == value) {
            candidate
        } else {
            candidate.multiply(SQRT_M1).mod(P)
        }
        return if (root.multiply(root).mod(P) == value) root else null
    }

    // ---- 编码工具 ----

    private fun clamp(hashPrefix: ByteArray): BigInteger {
        val clamped = hashPrefix.copyOf()
        clamped[0] = (clamped[0].toInt() and 248).toByte()
        clamped[31] = (clamped[31].toInt() and 127).toByte()
        clamped[31] = (clamped[31].toInt() or 64).toByte()
        return fromLittleEndian(clamped, 0, 32)
    }

    private fun reduce(hash: ByteArray): BigInteger = fromLittleEndian(hash, 0, 64).mod(L)

    private fun sha512(vararg parts: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-512")
        for (part in parts) digest.update(part)
        return digest.digest()
    }

    private fun toLittleEndian(value: BigInteger, length: Int): ByteArray {
        val bytes = value.toByteArray()
        var firstSignificant = 0
        while (firstSignificant < bytes.size && bytes[firstSignificant].toInt() == 0) {
            firstSignificant++
        }
        val significant = bytes.size - firstSignificant
        require(significant <= length) { "value does not fit in $length bytes" }
        val out = ByteArray(length)
        for (i in 0 until significant) {
            out[i] = bytes[bytes.size - 1 - i]
        }
        return out
    }

    private fun fromLittleEndian(bytes: ByteArray, offset: Int, length: Int): BigInteger {
        val bigEndian = ByteArray(length)
        for (i in 0 until length) {
            bigEndian[i] = bytes[offset + length - 1 - i]
        }
        return BigInteger(1, bigEndian)
    }
}
