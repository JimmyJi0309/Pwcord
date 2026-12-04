package com.jimmyji.pwcord.data.ssh

/** known_hosts 主键统一格式：普通主机 "host:port"，IPv6 用 "[addr]:port"。 */
fun formatHostPort(host: String, port: Int): String =
    if (host.contains(':') && !host.startsWith("[")) "[$host]:$port" else "$host:$port"
