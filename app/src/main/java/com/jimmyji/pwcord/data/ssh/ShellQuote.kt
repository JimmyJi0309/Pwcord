package com.jimmyji.pwcord.data.ssh

/**
 * POSIX shell 单引号转义：把 ' 变成 '\''。
 *
 * 命令统一包成 `bash -lc '<cmd>'`：登录 shell 会加载 /etc/profile 与用户的登录环境，
 * 从而拿到 systemctl/docker/nvm 等工具的 PATH；否则非交互登录下常见 command not found。
 */
fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

fun wrapForLoginShell(command: String): String = "bash -lc " + shellQuote(command)
