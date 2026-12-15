package ru.itmo.applang.platform

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import ru.itmo.applang.bytecode.BytecodeReader
import ru.itmo.applang.compiler.CompilationResult
import ru.itmo.applang.compiler.Compiler

class ServerSupportCompilerTest {
    @Test
    fun `server primitives compile into version 3_4 and round trip`() {
        val source = """
            fun check(c: ConnectionRef) {
                connectionKey(c);
                connectionByKey(1);
                unixTimeMs();
                sha256("abc");
                hmacSha256("0000000000000000000000000000000000000000000000000000000000000000", "abc");
                utf8Size("текст");
                compareUnsigned("18446744073709551615", "1");
                validateField("имя", 128);
                validateHex("00ff", 256);
                checkTimestamp("0", -1, 30000);
            }
            fun main() {}
        """.trimIndent()
        val result = Compiler.compile(source)
        assertTrue(result is CompilationResult.Success, result.diagnostics.toString())
        result as CompilationResult.Success
        assertEquals(4, result.module.versionMinor)
        assertEquals(result.module, BytecodeReader.readFromBytes(result.bytes))
        val codes = result.module.functions.first().instructions.map { it.opcode.code }
        (0x89..0x92).forEach { assertTrue(it in codes) }
    }
}
