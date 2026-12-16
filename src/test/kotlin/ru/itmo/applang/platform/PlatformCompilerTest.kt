package ru.itmo.applang.platform

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.Arguments
import ru.itmo.applang.bytecode.*
import ru.itmo.applang.compiler.CompilationResult
import ru.itmo.applang.compiler.Compiler
import ru.itmo.applang.compat.Examples
import ru.itmo.applang.compat.ReferenceInterpreter
import ru.itmo.applang.compat.Value

internal fun compilePlatform(source: String): CompilationResult.Success {
    val result = Compiler.compile(source)
    check(result is CompilationResult.Success) { result.diagnostics.joinToString("\n") }
    return result
}

class PlatformCompilerTest {
    @ParameterizedTest
    @MethodSource("operationNames")
    @DisplayName("Каждая операция проверяет арность и тип каждого аргумента")
    fun `all operation arguments reject incorrect types and counts`(name: String) {
        // Arrange
        val operation = PlatformCatalog.find(name)!!
        val parameters = operation.parameters.joinToString { "${it.name}: ${it.type}" }
        val arguments = operation.parameters.map { it.name }
        fun rejectedCall(args: List<String>, diagnostic: String) {
            val source = "fun check($parameters) { $name(${args.joinToString()}); } fun main() {}"
            val result = Compiler.compile(source)
            assertTrue(result is CompilationResult.Failure)
            assertTrue(result.diagnostics.any { it.code == diagnostic }, result.diagnostics.toString())
        }

        // Act / Assert
        val wrongCount = if (arguments.isEmpty()) listOf("1") else arguments.dropLast(1)
        rejectedCall(wrongCount, "ARITY_MISMATCH")
        operation.parameters.forEachIndexed { index, parameter ->
            val wrongType = arguments.toMutableList()
            wrongType[index] = if (parameter.type == ru.itmo.applang.ast.Type.INT) "\"wrong\"" else "1"
            rejectedCall(wrongType, "ARGUMENT_TYPE_MISMATCH")
        }
    }

    @Test
    @DisplayName("Все встроенные классы защищены от создания и записи каждого публичного поля")
    fun `every builtin type is protected at source level`() {
        // Arrange / Act / Assert
        for (type in PlatformAbi.classes) {
            val construction = Compiler.compile("fun main() { ${type.name}(); }")
            assertTrue(construction.diagnostics.any { it.code == "PLATFORM_CONSTRUCTION" }, type.name)
            for ((field, _) in type.fields) {
                val source = "fun check(value: ${type.name}) { value.$field = value.$field; } fun main() {}"
                val assignment = Compiler.compile(source)
                assertTrue(assignment.diagnostics.any { it.code == "PLATFORM_READ_ONLY" }, "${type.name}.$field")
            }
            val oldProfile = compilePlatform("class ${type.name} {} fun main() { ${type.name}(); }")
            assertEquals(2, oldProfile.module.versionMajor, type.name)
        }
    }

    @ParameterizedTest
    @MethodSource("operations")
    @DisplayName("Каждый вызов каталога получает свой контрактный опкод и сохраняет тип результата")
    fun `each catalog operation has its own opcode and typed result`(name: String, code: Int, resultType: String) {
        // Arrange: параметры передаются снаружи, без подделки платформенных ссылок.
        val function = PlatformCatalog.find(name)!!
        val params = function.parameters.joinToString { "${it.name}: ${it.type}" }
        val args = function.parameters.joinToString { it.name }
        val source = "fun check($params): $resultType { return $name($args); } fun main() {}"

        // Act
        val compiled = compilePlatform(source)
        val instructions = compiled.module.functions.first().instructions

        // Assert: номера выписаны независимо от таблицы реализации.
        assertEquals(3, compiled.module.versionMajor)
        val expectedMinor = when (code) {
            in 0x68..0x6E -> 2
            in 0x6F..0x88 -> 3
            in 0x89..0x92 -> 4
            in 0x93..0x98 -> 5
            in 0x66..0x67 -> 1
            else -> 0
        }
        assertEquals(expectedMinor, compiled.module.versionMinor)
        assertEquals(code, instructions[instructions.lastIndex - 1].opcode.code)
        assertEquals(listOf(Instruction.Return), instructions.takeLast(1))
        assertEquals(compiled.module, BytecodeReader.readFromBytes(compiled.bytes))
        assertEquals(1, instructions[instructions.lastIndex - 1].byteSize)
        assertEquals(function.parameters.indices.reversed().map { Instruction.LoadLocal(it) }, instructions.dropLast(2))
    }

    @Test
    @DisplayName("Все инструкции каталога и BIND_APP_STATE проходят сериализацию и чтение")
    fun `fixtures cover all platform instructions and event metadata`() {
        // Arrange / Act
        val calls = Examples.compile("platform_calls")
        val app = Examples.compile("platform_app")
        val netBro = Examples.compile("netbro_protocol")
        val database = compilePlatform("""
            fun main() {
                dbStartSession("0");
                dbGetSession("1");
                dbFinishSession("1", "30");
                dbSaveDetection("1\t10\t\t-7\t8\t9000\t12\t8765\t00ff");
                dbGetDetection("1");
                dbSessionHistory("1", "");
                dbDetectionsBetween("0", "18446744073709551615", "");
            }
        """.trimIndent())

        val groupCalls = PlatformCatalog.functions.filter { it.instruction.opcode.code in 0x6F..0x88 }
            .joinToString("\n") { function ->
                val args = function.parameters.joinToString { "\"1\"" }
                "${function.name}($args);"
            }
        val groups = compilePlatform("fun main() { $groupCalls }")
        assertEquals(3, groups.module.versionMinor)
        assertEquals(groups.module, BytecodeReader.readFromBytes(groups.bytes))

        // Assert
        val server = compilePlatform("""
            fun check(c: ConnectionRef) {
                connectionKey(c); connectionByKey(1); unixTimeMs(); sha256("abc");
                hmacSha256("00", "abc"); utf8Size("abc"); compareUnsigned("1", "2");
                validateField("abc", 128); validateHex("00", 1); checkTimestamp("0", -1, 0);
            }
            fun main() {}
        """.trimIndent())
        val geo = compilePlatform("""
            class AppState {}
            fun onAppTimer(state: AppState, nowMs: String) { println(nowMs); }
            fun show(window: WindowRef) { drawMap(window, ""); }
            fun main() {
                bindAppState(AppState());
                setAppTimer(1000); getDeviceHeading();
                dbReadMapSnapshotGeo("1", ""); dbSaveGroupDetectionGeo(""); dbReplayLegacyGroupDetection("");
            }
        """.trimIndent())
        assertEquals(5, geo.module.versionMinor)
        assertEquals(listOf(7), geo.module.events.handlers.map { it.eventKind })
        assertEquals(geo.module, BytecodeReader.readFromBytes(geo.bytes))
        val opcodes = (geo.module.functions + server.module.functions + groups.module.functions + calls.module.functions + app.module.functions + netBro.module.functions + database.module.functions)
            .flatMap { it.instructions }.map { it.opcode }.toSet()
        assertTrue(opcodes.containsAll(Opcode.entries.filter { it.sinceVersionMajor == 3 }))
        assertEquals(13, app.module.events.appStateClassIndex)
        assertEquals(listOf(1, 2, 3, 4), app.module.events.handlers.map { it.eventKind })
        assertEquals(listOf(2, 3, 3, 3), app.module.events.handlers.map { app.module.functions[it.functionIndex].paramCount })
        assertEquals(app.module, BytecodeReader.readFromBytes(app.bytes))
        assertEquals(0, calls.module.versionMinor)
        assertEquals(0, app.module.versionMinor)
        assertEquals(1, netBro.module.versionMinor)
        assertEquals(2, database.module.versionMinor)
        assertEquals(database.module, BytecodeReader.readFromBytes(database.bytes))
        assertTrue(Disassembler.disassemble(database.module).contains("DB_DETECTIONS_BETWEEN"))
        assertEquals(listOf(5, 6), netBro.module.events.handlers.map { it.eventKind })
        assertEquals(listOf(2, 1), netBro.module.events.handlers.map { netBro.module.functions[it.functionIndex].paramCount })
        assertEquals(netBro.module, BytecodeReader.readFromBytes(netBro.bytes))
        assertTrue(Disassembler.disassemble(app.module).contains(".events state=13"))
        assertEquals(listOf("WindowRef", "ListenerRef", "ConnectionRef", "PhotoRef", "Location", "Status",
            "WindowResult", "ListenerResult", "ConnectionResult", "PhotoResult", "LocationResult", "TextResult", "IntResult"),
            calls.module.classes.map { it.name })
    }

    @Test
    @DisplayName("Обработчики NetBro выбирают 3.1 и могут сосуществовать с четырьмя событиями 3.0")
    fun `netbro handlers extend the existing event table`() {
        val handlers = """
            fun onNetBroUpdate(state: AppState, message: String) {}
            fun onNetBroResyncRequired(state: AppState) {}
        """.trimIndent()
        val source = Examples.source("platform_app") + "\n" + handlers
        val compiled = compilePlatform(source)
        assertEquals(1, compiled.module.versionMinor)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), compiled.module.events.handlers.map { it.eventKind })
        assertEquals(compiled.module, BytecodeReader.readFromBytes(compiled.bytes))
        val mixed = compilePlatform(source + "\nfun startSession() { dbStartSession(\"0\"); }")
        assertEquals(2, mixed.module.versionMinor)
        assertEquals(compiled.module.events.handlers.map { it.eventKind }, mixed.module.events.handlers.map { it.eventKind })
        assertEquals(mixed.module, BytecodeReader.readFromBytes(mixed.bytes))
    }

    @Test
    @DisplayName("Публикация передаёт исходный JSON и возвращает Status")
    fun `netbro publication preserves the command and returns status`() {
        val compiled = compilePlatform("""
            fun main() {
                if (netbroSubscribe().ok) {
                    println(netbroPublish("{\"type\":\"join\",\"request_id\":\"р1\"}").ok);
                }
            }
        """.trimIndent())
        val calls = mutableListOf<Pair<Instruction, List<Value>>>()
        val status = Value.ObjectValue(5, arrayOf(Value.BoolValue(true), Value.IntValue(0), Value.StringValue("")))

        val result = ReferenceInterpreter(compiled.module, platformHost = { instruction, args ->
            calls += instruction to args
            status
        }).run()

        assertEquals(listOf(
            Instruction.NetBroSubscribe to emptyList(),
            Instruction.NetBroPublish to listOf(Value.StringValue("""{"type":"join","request_id":"р1"}""")),
        ), calls)
        assertEquals("true\n", result.stdout)
    }

    @Test
    @DisplayName("Аргументы платформы вычисляются справа налево и передаются host в исходном порядке")
    fun `platform arguments preserve observable evaluation and parameter order`() {
        // Arrange
        val compiled = compilePlatform("""
            fun number(): Int { println(7); return 7; }
            fun label(): String { println("label"); return "Фото"; }
            fun main() {
                val opened = openWindow("test");
                addButton(opened.value, number(), label());
            }
        """.trimIndent())
        val window = Value.ObjectValue(0, emptyArray())
        val calls = mutableListOf<Pair<Instruction, List<Value>>>()

        // Act: тестовый host проверяет мост; он не изображает работающую ОС.
        val execution = ReferenceInterpreter(compiled.module, platformHost = { instruction, args ->
            calls += instruction to args
            when (instruction) {
                Instruction.OpenWindow -> Value.ObjectValue(6, arrayOf(Value.BoolValue(true), Value.IntValue(0), Value.StringValue(""), window))
                Instruction.AddButton -> Value.ObjectValue(5, arrayOf(Value.BoolValue(true), Value.IntValue(0), Value.StringValue("")))
                else -> error("неожиданный вызов $instruction")
            }
        }).run()

        // Assert
        assertEquals("label\n7\n", execution.stdout)
        assertEquals(listOf(window, Value.IntValue(7), Value.StringValue("Фото")), calls.last().second)
        assertEquals(2, calls.size)
    }

    @ParameterizedTest
    @MethodSource("rejections")
    @DisplayName("Платформенные типы, аргументы и сигнатуры событий защищены диагностикой языка")
    fun `invalid platform source has a stable diagnostic`(source: String, code: String) {
        // Act
        val result = Compiler.compile(source)
        // Assert
        assertTrue(result is CompilationResult.Failure)
        assertTrue(result.diagnostics.any { it.code == code }, result.diagnostics.toString())
    }

    @Test
    @DisplayName("Обычные программы сохраняют прежние профили, включая пользовательские имена классов")
    fun `old profiles and nonplatform user types remain supported`() {
        val procedural = compilePlatform("fun main() {}").module
        val objects = compilePlatform("class WindowRef {} fun main() { WindowRef(); }").module
        assertEquals(1 to 0, procedural.versionMajor to procedural.versionMinor)
        assertEquals(2 to 0, objects.versionMajor to objects.versionMinor)
        assertEquals(185, Examples.compile("counter").bytes.size)
        assertEquals(3, compilePlatform("fun helper(result: IntResult): Int { return result.value; } fun main() {}").module.versionMajor)
    }

    companion object {
        @JvmStatic fun operationNames() = PlatformAbi.instructions.keys.toList()

        @JvmStatic fun operations() = listOf(
            Arguments.of("openWindow", 0x50, "WindowResult"), Arguments.of("setText", 0x51, "Status"),
            Arguments.of("addButton", 0x52, "Status"), Arguments.of("addTextInput", 0x53, "Status"),
            Arguments.of("getText", 0x54, "TextResult"), Arguments.of("drawImage", 0x55, "Status"),
            Arguments.of("drawMarker", 0x56, "Status"), Arguments.of("listen", 0x57, "ListenerResult"),
            Arguments.of("connect", 0x58, "ConnectionResult"), Arguments.of("sendText", 0x59, "Status"),
            Arguments.of("closeConnection", 0x5A, "Status"), Arguments.of("closeListener", 0x5B, "Status"),
            Arguments.of("capturePhoto", 0x5C, "PhotoResult"), Arguments.of("uploadPhoto", 0x5D, "TextResult"),
            Arguments.of("getDeviceLocation", 0x5E, "LocationResult"), Arguments.of("releasePhoto", 0x5F, "Status"),
            Arguments.of("readText", 0x60, "TextResult"), Arguments.of("writeText", 0x61, "Status"),
            Arguments.of("formatInt", 0x62, "String"), Arguments.of("parseInt", 0x63, "IntResult"),
            Arguments.of("getField", 0x64, "TextResult"),
            Arguments.of("netbroSubscribe", 0x66, "Status"),
            Arguments.of("netbroPublish", 0x67, "Status"),
            Arguments.of("dbStartSession", 0x68, "TextResult"),
            Arguments.of("dbGetSession", 0x69, "TextResult"),
            Arguments.of("dbFinishSession", 0x6A, "Status"),
            Arguments.of("dbSaveDetection", 0x6B, "TextResult"),
            Arguments.of("dbGetDetection", 0x6C, "TextResult"),
            Arguments.of("dbSessionHistory", 0x6D, "TextResult"),
            Arguments.of("dbDetectionsBetween", 0x6E, "TextResult"),
            Arguments.of("dbRegisterParticipant", 0x6F, "TextResult"),
            Arguments.of("dbGetParticipant", 0x70, "TextResult"),
            Arguments.of("dbFindParticipant", 0x71, "TextResult"),
            Arguments.of("dbListParticipants", 0x72, "TextResult"),
            Arguments.of("dbCreateGroup", 0x73, "TextResult"),
            Arguments.of("dbUpdateGroup", 0x74, "TextResult"),
            Arguments.of("dbCloseGroup", 0x75, "TextResult"),
            Arguments.of("dbGetGroup", 0x76, "TextResult"),
            Arguments.of("dbGetMapSettings", 0x77, "TextResult"),
            Arguments.of("dbListGroups", 0x78, "TextResult"),
            Arguments.of("dbAddGroupMember", 0x79, "TextResult"),
            Arguments.of("dbLeaveGroup", 0x7A, "TextResult"),
            Arguments.of("dbGetGroupMembership", 0x7B, "TextResult"),
            Arguments.of("dbListGroupMembers", 0x7C, "TextResult"),
            Arguments.of("dbCreateInvitation", 0x7D, "TextResult"),
            Arguments.of("dbRevokeInvitation", 0x7E, "TextResult"),
            Arguments.of("dbGetInvitation", 0x7F, "TextResult"),
            Arguments.of("dbFindInvitation", 0x80, "TextResult"),
            Arguments.of("dbJoinGroupByInvitation", 0x81, "TextResult"),
            Arguments.of("dbSaveGroupDetection", 0x82, "TextResult"),
            Arguments.of("dbGetGroupDetection", 0x83, "TextResult"),
            Arguments.of("dbGetMapPoint", 0x84, "TextResult"),
            Arguments.of("dbListGroupPoints", 0x85, "TextResult"),
            Arguments.of("dbReadMapSnapshot", 0x86, "TextResult"),
            Arguments.of("dbGetOperationResult", 0x87, "TextResult"),
            Arguments.of("dbReplayOperation", 0x88, "TextResult"),
            Arguments.of("dbSaveGroupDetectionGeo", 0x93, "TextResult"),
            Arguments.of("dbReadMapSnapshotGeo", 0x94, "TextResult"),
            Arguments.of("dbReplayLegacyGroupDetection", 0x95, "TextResult"),
            Arguments.of("getDeviceHeading", 0x96, "IntResult"),
            Arguments.of("drawMap", 0x97, "Status"),
            Arguments.of("setAppTimer", 0x98, "Status"),
        )

        @JvmStatic fun rejections() = listOf(
            Arguments.of("fun main() { openWindow(1); }", "ARGUMENT_TYPE_MISMATCH"),
            Arguments.of("fun main() { addButton(); }", "ARITY_MISMATCH"),
            Arguments.of("fun main() { WindowRef(); }", "PLATFORM_CONSTRUCTION"),
            Arguments.of("fun main() { val r = openWindow(\"x\"); r.ok = false; }", "PLATFORM_READ_ONLY"),
            Arguments.of("class WindowRef {} fun main() { capturePhoto(); }", "DUPLICATE_CLASS"),
            Arguments.of("fun capturePhoto() {} fun main() {}", "NAME_CONFLICT"),
            Arguments.of("fun main() { bindAppState(1); }", "INVALID_APP_STATE"),
            Arguments.of("class AppState {} fun main() { bindAppState(1); }", "ARGUMENT_TYPE_MISMATCH"),
            Arguments.of("class AppState {} fun main() { val x = bindAppState(AppState()); }", "NO_VALUE"),
            Arguments.of("class AppState {} fun onButtonClick(state: AppState) {} fun main() {}", "INVALID_EVENT_HANDLER"),
            Arguments.of("class AppState {} fun onButtonClick(state: AppState, id: Int): Int { return 0; } fun main() {}", "INVALID_EVENT_HANDLER"),
            Arguments.of("fun onButtonClick(state: Int, id: Int) {} fun main() {}", "INVALID_APP_STATE"),
            Arguments.of("class AppState { fun onButtonClick(id: Int) {} } fun main() {}", "INVALID_EVENT_HANDLER"),
            Arguments.of("class AppState {} fun onNetBroUpdate(state: AppState, message: Int) {} fun main() {}", "INVALID_EVENT_HANDLER"),
            Arguments.of("class AppState {} fun onNetBroResyncRequired(state: AppState, message: String) {} fun main() {}", "INVALID_EVENT_HANDLER"),
            Arguments.of("fun onNetBroUpdate(state: Int, message: String) {} fun main() {}", "INVALID_APP_STATE"),
            Arguments.of("fun main() { println(capturePhoto()); }", "ARGUMENT_TYPE_MISMATCH"),
            Arguments.of("fun main() { val r = capturePhoto(); val x = r == r; }", "INVALID_OPERAND_TYPE"),
        )
    }
}
