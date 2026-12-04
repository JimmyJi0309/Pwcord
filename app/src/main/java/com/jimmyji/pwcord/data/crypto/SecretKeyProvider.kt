package com.jimmyji.pwcord.data.crypto

import javax.crypto.SecretKey

/**
 * 密钥来源抽象：生产实现是 AndroidKeystore；JVM 单测注入软件密钥。
 * 这样 [AesGcmCipher] 保持纯 JVM、可测，且生产路径行为与规格一致。
 */
interface SecretKeyProvider {
    fun key(): SecretKey
}
