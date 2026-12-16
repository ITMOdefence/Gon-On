package ru.itmo.applang.bytecode

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Сериализует [BytecodeModule] в бинарный формат `.albc`, описанный в docs/BYTECODE_SPEC.md.
 * Формат — big-endian (сетевой порядок байт), что совпадает с поведением [DataOutputStream]
 * "из коробки", поэтому явного byte-swap здесь нет.
 *
 * Публичные методы не выдают заведомо невалидный результат (BASE-06): модуль проверяется
 * [BytecodeVerifier] до сериализации, а готовые байты — строгим [BytecodeReader], который
 * обязан прочитать ровно тот же модуль. Так проверяется реальная раскладка файла, а не только
 * модель в памяти. При любой ошибке бросается [BytecodeFormatException] и файл не создаётся.
 */
object BytecodeWriter {
    const val MAGIC = "ALBC"

    private const val TAG_INT = 1
    private const val TAG_BOOL = 2
    private const val TAG_STRING = 3

    fun writeToBytes(module: BytecodeModule): ByteArray {
        BytecodeVerifier.verify(module)
        val bytes = serialize(module)
        val reread = BytecodeReader.readFromBytes(bytes)
        if (reread != module) {
            throw BytecodeFormatException(
                BytecodeIssue.LAYOUT,
                "записанные байты читаются как другой модуль: сериализация несимметрична чтению",
            )
        }
        return bytes
    }

    /**
     * Запись в файл только после полной проверки и атомарно: байты пишутся во временный файл
     * рядом с целевым и переносятся на его место. Существующий файл не перезаписывается
     * невалидными или частично записанными данными.
     */
    fun writeToFile(module: BytecodeModule, path: Path) {
        val bytes = writeToBytes(module)
        val directory = path.toAbsolutePath().parent
        val temporary = Files.createTempFile(directory, ".${path.fileName}.", ".tmp")
        try {
            Files.write(temporary, bytes)
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    /**
     * Сериализация без проверок. Только для тестов и генерации заведомо неверных файлов набора
     * совместимости: результат может нарушать контракт GVM.
     */
    internal fun serialize(module: BytecodeModule): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            writeHeader(out, module)
            writeConstants(out, module.constants)
            writeFunctionTable(out, module.functions)
            if (module.isObjectProfile) {
                writeClassTable(out, module.classes)
            }
            if (module.isPlatformProfile) {
                out.writeU16(module.events.appStateClassIndex, "app_state_class_idx")
                out.writeU16(module.events.handlers.size, "handler_count")
                for (handler in module.events.handlers) {
                    out.writeU8(handler.eventKind, "event_kind")
                    out.writeU16(handler.functionIndex, "function_idx обработчика")
                }
            }
            writeCodeSection(out, module.functions)
        }
        return buffer.toByteArray()
    }

    private fun checkedCodeSize(size: Long): Long {
        if (size > FormatLimits.MAX_CODE_BYTES) {
            throw BytecodeFormatException(
                BytecodeIssue.RESOURCE_LIMIT,
                "размер кода $size байт превышает предел реализации компилятора ${FormatLimits.MAX_CODE_BYTES}",
            )
        }
        return size
    }

    // Запись полей с проверкой разрядности: значение, не помещающееся в поле, — ошибка, а не
    // молчаливое усечение младших битов (например, local_count = 256 не может стать 0).

    private fun DataOutputStream.writeU8(value: Int, field: String) {
        checkRange(value.toLong(), FormatLimits.MAX_U8.toLong(), field)
        writeByte(value)
    }

    private fun DataOutputStream.writeU16(value: Int, field: String) {
        checkRange(value.toLong(), FormatLimits.MAX_U16.toLong(), field)
        writeShort(value)
    }

    private fun DataOutputStream.writeU32(value: Long, field: String) {
        checkRange(value, FormatLimits.MAX_U32, field)
        writeInt(value.toInt())
    }

    private fun checkRange(value: Long, max: Long, field: String) {
        if (value < 0 || value > max) {
            throw BytecodeFormatException(BytecodeIssue.LAYOUT, "$field = $value не помещается в поле (0..$max)")
        }
    }

    private fun writeHeader(out: DataOutputStream, module: BytecodeModule) {
        out.writeBytes(MAGIC) // 4 ASCII-байта, ровно как объявлено в заголовке
        out.writeU16(module.versionMajor, "version_major")
        out.writeU16(module.versionMinor, "version_minor")
        out.writeU16(0, "flags") // flags, во всех поддерживаемых профилях 0
        out.writeU16(module.entryFunctionIndex, "entry_function_idx")
    }

    private fun writeConstants(out: DataOutputStream, constants: List<ConstantValue>) {
        out.writeU16(constants.size, "constant_count")
        for (constant in constants) {
            when (constant) {
                is ConstantValue.IntConst -> {
                    out.writeByte(TAG_INT)
                    out.writeInt(constant.value)
                }
                is ConstantValue.BoolConst -> {
                    out.writeByte(TAG_BOOL)
                    out.writeByte(if (constant.value) 1 else 0)
                }
                is ConstantValue.StringConst -> {
                    out.writeByte(TAG_STRING)
                    val bytes = StringConstraints.encode(constant.value)
                    out.writeInt(bytes.size)
                    out.write(bytes)
                }
            }
        }
    }

    private fun writeFunctionTable(out: DataOutputStream, functions: List<FunctionEntry>) {
        out.writeU16(functions.size, "function_count")
        var offset = 0L
        for (function in functions) {
            out.writeU16(function.nameConstIndex, "name_const_idx функции '${function.name}'")
            out.writeU8(function.paramCount, "param_count функции '${function.name}'")
            out.writeU8(function.localCount, "local_count функции '${function.name}'")
            out.writeU32(offset, "code_offset функции '${function.name}'")
            out.writeU32(function.codeByteSize, "code_length функции '${function.name}'")
            offset = checkedCodeSize(offset + function.codeByteSize)
        }
    }

    /** ClassTable профиля 2.0: между таблицей функций и `code_size`; запись класса — 6 + 5·поля + 2·методы байт. */
    private fun writeClassTable(out: DataOutputStream, classes: List<ClassEntry>) {
        out.writeU16(classes.size, "class_count")
        for (classEntry in classes) {
            out.writeU16(classEntry.nameConstIndex, "name_const_idx класса '${classEntry.name}'")
            out.writeU16(classEntry.fields.size, "field_count класса '${classEntry.name}'")
            for (field in classEntry.fields) {
                out.writeU16(field.nameConstIndex, "name_const_idx поля '${classEntry.name}.${field.name}'")
                out.writeU8(field.type.tag, "type_tag поля '${classEntry.name}.${field.name}'")
                out.writeU16(field.type.classIndex, "type_class_idx поля '${classEntry.name}.${field.name}'")
            }
            out.writeU16(classEntry.methodFunctionIndices.size, "method_count класса '${classEntry.name}'")
            for (functionIndex in classEntry.methodFunctionIndices) {
                out.writeU16(functionIndex, "function_idx метода класса '${classEntry.name}'")
            }
        }
    }

    private fun writeCodeSection(out: DataOutputStream, functions: List<FunctionEntry>) {
        val codeBytes = ByteArrayOutputStream()
        DataOutputStream(codeBytes).use { code ->
            for (function in functions) {
                for (instruction in function.instructions) {
                    writeInstruction(code, instruction)
                }
            }
        }
        val bytes = codeBytes.toByteArray()
        val declaredSize = functions.sumOf { it.codeByteSize }
        if (bytes.size.toLong() != declaredSize) {
            throw BytecodeFormatException(
                BytecodeIssue.LAYOUT,
                "записано ${bytes.size} байт кода, а сумма длин функций равна $declaredSize",
            )
        }
        out.writeU32(bytes.size.toLong(), "code_size")
        out.write(bytes)
    }

    private fun writeInstruction(out: DataOutputStream, instruction: Instruction) {
        out.writeByte(instruction.opcode.code)
        when (instruction) {
            is Instruction.LoadConst -> out.writeU16(instruction.constIndex, "индекс константы LOAD_CONST")
            is Instruction.LoadLocal -> out.writeU8(instruction.slot, "слот LOAD_LOCAL")
            is Instruction.StoreLocal -> out.writeU8(instruction.slot, "слот STORE_LOCAL")
            is Instruction.Jump -> out.writeU32(instruction.target.toLong(), "цель JUMP")
            is Instruction.JumpIfFalse -> out.writeU32(instruction.target.toLong(), "цель JUMP_IF_FALSE")
            is Instruction.Call -> out.writeU16(instruction.functionIndex, "индекс функции CALL")
            is Instruction.AllocObject -> out.writeU16(instruction.classIndex, "индекс класса ALLOC_OBJECT")
            is Instruction.GetField -> {
                out.writeU16(instruction.classIndex, "индекс класса GET_FIELD")
                out.writeU16(instruction.fieldIndex, "индекс поля GET_FIELD")
            }
            is Instruction.SetField -> {
                out.writeU16(instruction.classIndex, "индекс класса SET_FIELD")
                out.writeU16(instruction.fieldIndex, "индекс поля SET_FIELD")
            }
            // Инструкции без операндов: только что записанного байта опкода достаточно.
            Instruction.Add, Instruction.Sub, Instruction.Mul, Instruction.Div, Instruction.Mod,
            Instruction.Neg, Instruction.Concat, Instruction.CmpEq, Instruction.CmpNe,
            Instruction.CmpLt, Instruction.CmpGt, Instruction.CmpLe, Instruction.CmpGe,
            Instruction.Not, Instruction.Return, Instruction.ReturnVoid, Instruction.Print,
            Instruction.Println, Instruction.Pop,
            Instruction.OpenWindow,
            Instruction.SetText,
            Instruction.AddButton,
            Instruction.AddTextInput,
            Instruction.GetText,
            Instruction.DrawImage,
            Instruction.DrawMarker,
            Instruction.Listen,
            Instruction.Connect,
            Instruction.SendText,
            Instruction.CloseConnection,
            Instruction.CloseListener,
            Instruction.CapturePhoto,
            Instruction.UploadPhoto,
            Instruction.GetDeviceLocation,
            Instruction.ReleasePhoto,
            Instruction.ReadText,
            Instruction.WriteText,
            Instruction.FormatInt,
            Instruction.ParseInt,
            Instruction.GetTextField,
            Instruction.BindAppState,
            Instruction.NetBroSubscribe,
            Instruction.NetBroPublish,
            Instruction.DbStartSession,
            Instruction.DbGetSession,
            Instruction.DbFinishSession,
            Instruction.DbSaveDetection,
            Instruction.DbGetDetection,
            Instruction.DbSessionHistory,
            Instruction.DbDetectionsBetween,
            Instruction.DbRegisterParticipant,
            Instruction.DbGetParticipant,
            Instruction.DbFindParticipant,
            Instruction.DbListParticipants,
            Instruction.DbCreateGroup,
            Instruction.DbUpdateGroup,
            Instruction.DbCloseGroup,
            Instruction.DbGetGroup,
            Instruction.DbGetMapSettings,
            Instruction.DbListGroups,
            Instruction.DbAddGroupMember,
            Instruction.DbLeaveGroup,
            Instruction.DbGetGroupMembership,
            Instruction.DbListGroupMembers,
            Instruction.DbCreateInvitation,
            Instruction.DbRevokeInvitation,
            Instruction.DbGetInvitation,
            Instruction.DbFindInvitation,
            Instruction.DbJoinGroupByInvitation,
            Instruction.DbSaveGroupDetection,
            Instruction.DbGetGroupDetection,
            Instruction.DbGetMapPoint,
            Instruction.DbListGroupPoints,
            Instruction.DbReadMapSnapshot,
            Instruction.DbGetOperationResult,
            Instruction.ConnectionKey,
            Instruction.ConnectionByKey,
            Instruction.UnixTimeMs,
            Instruction.Sha256,
            Instruction.HmacSha256,
            Instruction.Utf8Size,
            Instruction.CompareUnsigned,
            Instruction.ValidateField,
            Instruction.ValidateHex,
            Instruction.CheckTimestamp,
            Instruction.DbSaveGroupDetectionGeo,
            Instruction.DbReadMapSnapshotGeo,
            Instruction.DbReplayLegacyGroupDetection,
            Instruction.GetDeviceHeading,
            Instruction.DrawMap,
            Instruction.SetAppTimer,
            Instruction.DbReplayOperation,
                -> Unit
        }
    }
}
