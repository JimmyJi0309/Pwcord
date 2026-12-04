package com.jimmyji.pwcord.data.ssh

import org.junit.Assert.assertEquals
import org.junit.Test

class ShellQuoteTest {

    @Test
    fun emptyStringBecomesEmptyQuotes() {
        assertEquals("''", shellQuote(""))
    }

    @Test
    fun plainCommandIsWrappedInSingleQuotes() {
        assertEquals("'uptime'", shellQuote("uptime"))
        assertEquals("'systemctl restart nginx'", shellQuote("systemctl restart nginx"))
    }

    @Test
    fun singleQuoteIsEscaped() {
        // don't  ->  'don'\''t'
        assertEquals("'don'\\''t'", shellQuote("don't"))
        assertEquals("''\\'''", shellQuote("'"))
        assertEquals("'a'\\''b'\\''c'", shellQuote("a'b'c"))
    }

    @Test
    fun shellMetacharactersStayLiteral() {
        assertEquals("'echo \$HOME; rm -rf /'", shellQuote("echo \$HOME; rm -rf /"))
        assertEquals("'`whoami` && \"x\" | tee'", shellQuote("`whoami` && \"x\" | tee"))
        assertEquals("'a\nb'", shellQuote("a\nb"))
    }

    @Test
    fun unicodeIsPreserved() {
        assertEquals("'重启 nginx'", shellQuote("重启 nginx"))
    }

    @Test
    fun loginShellWrapping() {
        assertEquals("bash -lc 'uptime'", wrapForLoginShell("uptime"))
        assertEquals("bash -lc 'echo it'\\''s ok'", wrapForLoginShell("echo it's ok"))
    }
}
