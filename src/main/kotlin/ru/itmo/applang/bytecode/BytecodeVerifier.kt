package ru.itmo.applang.bytecode

import ru.itmo.applang.platform.PlatformAbi

/**
 * Проверка готового модуля по правилам загрузчика и верификатора GVM до записи файла
 * (docs/backlog/base.md, BASE-06). Типизация AST не гарантирует отсутствие ошибок генератора,
 * разрешения меток и сериализации, поэтому каждый модуль, который пишет [BytecodeWriter] и
 * возвращает [BytecodeReader], проходит эту проверку целиком:
 *
 * 1. заголовок и таблицы — поддерживаемый профиль, количества, entry, имена функций;
 * 2. все инструкции, включая недостижимые, — индексы констант / слотов / функций, цели переходов
 *    только на начало инструкции своей функции, отсутствие смешения RETURN и RETURN_VOID;
 * 3. режим возврата каждой функции (VALUE / VOID / NONE), выводимый из её инструкций —
 *    в `.albc` нет поля типа результата;
 * 4. высоты операндного стека по графу управления: начальная высота 0, отсутствие underflow,
 *    одинаковая высота в точках слияния, отсутствие достижимого выхода за конец функции,
 *    ровно 1 значение на RETURN и 0 на RETURN_VOID.
 *
 * Это проверка количества значений, а не их типов: корректность Int / Bool / String
 * обеспечивает TypeChecker. Нарушение сообщается [BytecodeFormatException] с категорией GVM.
 */
object BytecodeVerifier {

    /** Арность нормального возврата функции, выведенная из её инструкций возврата. */
    enum class ReturnMode {
        /** Есть RETURN, нет RETURN_VOID: CALL оставляет одно значение. */
        VALUE,

        /** Есть RETURN_VOID, нет RETURN: CALL ничего не оставляет. */
        VOID,

        /** Нет инструкций возврата: после CALL нет нормального продолжения. */
        NONE,
    }

    /** Имя класса и поля в ClassTable 2.0 — идентификатор Go&on. */
    private val IDENTIFIER = Regex("[A-Za-z_][A-Za-z0-9_]*")

    fun verify(module: BytecodeModule) {
        verifyHeader(module)
        verifyConstants(module)
        verifyFunctionTable(module)
        verifyClassTable(module)
        val returnModes = module.functions.mapIndexed { index, function -> returnModeOf(index, function) }
        verifyPlatform(module, returnModes)
        module.functions.forEachIndexed { index, function ->
            val offsets = instructionOffsets(index, function)
            verifyInstructions(module, index, function, offsets)
            verifyStackHeights(module, index, function, offsets, returnModes)
        }
    }

    private fun verifyPlatform(module: BytecodeModule, returnModes: List<ReturnMode>) {
        if (!module.isPlatformProfile) {
            if (module.events != EventTable()) fail(BytecodeIssue.LAYOUT, "EventTable допустима только в 3.x")
            return
        }
        if (module.classes.size < FormatLimits.PLATFORM_CLASS_COUNT) {
            fail(BytecodeIssue.PLATFORM_TYPE, "отсутствует встроенный префикс классов 3.0")
        }
        PlatformAbi.classes.forEachIndexed { index, expected ->
            val actual = module.classes[index]
            if (actual.name != expected.name || actual.methodFunctionIndices.isNotEmpty() ||
                actual.fields.map { it.name to it.type } != expected.fields.map { it.first to PlatformAbi.fieldType(it.second) }) {
                fail(BytecodeIssue.PLATFORM_TYPE, "неверное определение встроенного класса #$index ${expected.name}")
            }
        }
        val events = module.events
        if (events.appStateClassIndex == FormatLimits.NO_CLASS_INDEX) {
            if (events.handlers.isNotEmpty()) fail(BytecodeIssue.EVENT_TABLE, "обработчикам нужен класс AppState")
        } else {
            val state = module.classes.getOrNull(events.appStateClassIndex)
            if (events.appStateClassIndex < FormatLimits.PLATFORM_CLASS_COUNT || state?.name != "AppState") {
                fail(BytecodeIssue.EVENT_TABLE, "app_state_class_idx должен указывать на пользовательский класс AppState")
            }
        }
        if (events.handlers.size > FormatLimits.maxEventHandlers(module.versionMinor)) {
            fail(BytecodeIssue.EVENT_TABLE, "слишком много обработчиков")
        }
        var previousKind = 0
        val functions = mutableSetOf<Int>()
        val methods = module.classes.flatMap { it.methodFunctionIndices }.toSet()
        for (handler in events.handlers) {
            val expected = PlatformAbi.events.firstOrNull { it.kind == handler.eventKind }
                ?: fail(BytecodeIssue.EVENT_TABLE, "неизвестный event_kind ${handler.eventKind}")
            if (module.versionMinor < expected.sinceVersionMinor) {
                fail(BytecodeIssue.EVENT_TABLE, "event_kind ${handler.eventKind} недопустим в профиле ${module.versionMajor}.${module.versionMinor}")
            }
            val function = module.functions.getOrNull(handler.functionIndex)
                ?: fail(BytecodeIssue.EVENT_TABLE, "неверный индекс функции обработчика")
            if (handler.eventKind <= previousKind || !functions.add(handler.functionIndex) ||
                handler.functionIndex == module.entryFunctionIndex || handler.functionIndex in methods ||
                function.paramCount != expected.arguments.size || returnModes[handler.functionIndex] != ReturnMode.VOID) {
                fail(BytecodeIssue.EVENT_TABLE, "неверное описание обработчика ${handler.eventKind}")
            }
            previousKind = handler.eventKind
        }
    }

    /** Режимы возврата всех функций модуля; используется и дизассемблером, и тестами. */
    fun returnModes(module: BytecodeModule): List<ReturnMode> =
        module.functions.mapIndexed { index, function -> returnModeOf(index, function) }

    private fun verifyHeader(module: BytecodeModule) {
        if ((module.versionMajor to module.versionMinor) !in BytecodeModule.SUPPORTED_VERSIONS) {
            fail(
                BytecodeIssue.VERSION,
                "версия формата ${module.versionMajor}.${module.versionMinor} не поддерживается " +
                    "(поддерживаются ${BytecodeModule.SUPPORTED_VERSIONS.joinToString { "${it.first}.${it.second}" }})",
            )
        }
        if (!module.isObjectProfile && module.classes.isNotEmpty()) {
            fail(BytecodeIssue.LAYOUT, "в профиле 1.0 нет таблицы классов, а модуль содержит ${module.classes.size} классов")
        }
    }

    /**
     * ClassTable 2.0: имена классов и полей — непустые идентификаторы, уникальные (классы — в
     * модуле, поля — в классе); тип-класс поля ссылается на существующий класс; метод — функция
     * общей таблицы с `this` (param_count >= 1), принадлежащая ровно одному классу. Точка входа
     * 2.0 запускается без аргументов и методом не является.
     */
    private fun verifyClassTable(module: BytecodeModule) {
        if (!module.isObjectProfile) return
        if (module.classes.size > FormatLimits.MAX_TABLE_ENTRIES) {
            fail(BytecodeIssue.LAYOUT, "таблица содержит ${module.classes.size} классов, максимум ${FormatLimits.MAX_TABLE_ENTRIES}")
        }
        val entry = module.functions[module.entryFunctionIndex]
        if (entry.paramCount != 0) {
            fail(BytecodeIssue.ENTRY, "точка входа '${entry.name}' объектного профиля должна иметь param_count = 0, а не ${entry.paramCount}")
        }

        val classNames = mutableSetOf<String>()
        val methodOwners = mutableMapOf<Int, Int>()
        module.classes.forEachIndexed { classIndex, classEntry ->
            val where = "класс #$classIndex '${classEntry.name}'"
            checkName(module, classEntry.nameConstIndex, classEntry.name, BytecodeIssue.CLASS_NAME, where)
            if (!classNames.add(classEntry.name)) {
                fail(BytecodeIssue.CLASS_NAME, "$where: имя класса повторяется")
            }
            if (classEntry.fields.size > FormatLimits.MAX_TABLE_ENTRIES || classEntry.methodFunctionIndices.size > FormatLimits.MAX_TABLE_ENTRIES) {
                fail(BytecodeIssue.LAYOUT, "$where: число полей или методов не помещается в u16")
            }

            val fieldNames = mutableSetOf<String>()
            classEntry.fields.forEachIndexed { fieldIndex, field ->
                val fieldWhere = "$where, поле #$fieldIndex '${field.name}'"
                checkName(module, field.nameConstIndex, field.name, BytecodeIssue.FIELD_NAME, fieldWhere)
                if (!fieldNames.add(field.name)) {
                    fail(BytecodeIssue.FIELD_NAME, "$fieldWhere: имя поля повторяется в классе")
                }
                val type = field.type
                if (type is FieldType.ObjectType && type.classIndex !in module.classes.indices) {
                    fail(BytecodeIssue.FIELD_TYPE, "$fieldWhere: тип-класс #${type.classIndex} вне таблицы классов")
                }
            }

            for (functionIndex in classEntry.methodFunctionIndices) {
                val method = module.functions.getOrNull(functionIndex)
                    ?: fail(BytecodeIssue.METHOD_INDEX, "$where: метод #$functionIndex вне таблицы функций")
                if (method.paramCount < 1) {
                    fail(BytecodeIssue.METHOD_INDEX, "$where: у метода '${method.name}' нет параметра this (param_count = 0)")
                }
                methodOwners.put(functionIndex, classIndex)?.let { previous ->
                    fail(BytecodeIssue.METHOD_INDEX, "$where: функция '${method.name}' уже является методом класса #$previous")
                }
                if (functionIndex == module.entryFunctionIndex) {
                    fail(BytecodeIssue.ENTRY, "$where: точка входа '${method.name}' не может быть методом")
                }
            }
        }
    }

    private fun checkName(module: BytecodeModule, constIndex: Int, name: String, issue: BytecodeIssue, where: String) {
        val constant = module.constants.getOrNull(constIndex) as? ConstantValue.StringConst
            ?: fail(issue, "$where: name_const_idx = $constIndex не ссылается на String-константу")
        if (constant.value != name) {
            fail(issue, "$where: имя в модели не совпадает с константой '${constant.value}'")
        }
        if (!IDENTIFIER.matches(name)) {
            fail(issue, "$where: имя '$name' не является идентификатором Go&on")
        }
    }

    private fun verifyConstants(module: BytecodeModule) {
        if (module.constants.size > FormatLimits.MAX_TABLE_ENTRIES) {
            fail(
                BytecodeIssue.LAYOUT,
                "пул содержит ${module.constants.size} констант, максимум ${FormatLimits.MAX_TABLE_ENTRIES}",
            )
        }
        module.constants.forEachIndexed { index, constant ->
            if (constant is ConstantValue.StringConst) {
                StringConstraints.violation(constant.value)?.let { fail(BytecodeIssue.STRING, "константа #$index: $it") }
            }
        }
    }

    private fun verifyFunctionTable(module: BytecodeModule) {
        val count = module.functions.size
        if (count == 0) {
            fail(BytecodeIssue.LAYOUT, "таблица функций пуста: загружаемой программе нужна хотя бы одна функция")
        }
        if (count > FormatLimits.MAX_TABLE_ENTRIES) {
            fail(BytecodeIssue.LAYOUT, "таблица содержит $count функций, максимум ${FormatLimits.MAX_TABLE_ENTRIES}")
        }
        if (module.entryFunctionIndex !in 0 until count) {
            fail(BytecodeIssue.ENTRY, "entry_function_idx = ${module.entryFunctionIndex} вне таблицы из $count функций")
        }

        var totalCodeSize = 0L
        module.functions.forEachIndexed { index, function ->
            val where = functionContext(index, function)
            val name = module.constants.getOrNull(function.nameConstIndex)
            if (name !is ConstantValue.StringConst) {
                fail(
                    BytecodeIssue.FUNCTION_NAME,
                    "$where: name_const_idx = ${function.nameConstIndex} не ссылается на String-константу",
                )
            }
            if (name.value != function.name) {
                fail(BytecodeIssue.FUNCTION_NAME, "$where: имя в модели не совпадает с константой '${name.value}'")
            }
            if (function.paramCount !in 0..FormatLimits.MAX_PARAMETERS) {
                fail(BytecodeIssue.LAYOUT, "$where: param_count = ${function.paramCount} не помещается в u8")
            }
            if (function.localCount !in 0..FormatLimits.MAX_LOCAL_SLOTS) {
                fail(BytecodeIssue.LAYOUT, "$where: local_count = ${function.localCount} не помещается в u8")
            }
            if (function.paramCount > function.localCount) {
                fail(
                    BytecodeIssue.PARAMETERS,
                    "$where: param_count = ${function.paramCount} больше local_count = ${function.localCount}",
                )
            }
            if (function.instructions.isEmpty()) {
                fail(BytecodeIssue.LAYOUT, "$where: code_length = 0, у функции нет ни одной инструкции")
            }
            totalCodeSize += function.codeByteSize
            if (totalCodeSize > FormatLimits.MAX_CODE_BYTES) {
                fail(
                    BytecodeIssue.RESOURCE_LIMIT,
                    "суммарный размер кода превышает предел реализации ${FormatLimits.MAX_CODE_BYTES} байт",
                )
            }
        }
    }

    /** Смещение начала каждой инструкции от начала функции; последний элемент — длина кода. */
    private fun instructionOffsets(index: Int, function: FunctionEntry): LongArray {
        val offsets = LongArray(function.instructions.size + 1)
        function.instructions.forEachIndexed { i, instruction ->
            offsets[i + 1] = offsets[i] + instruction.byteSize
        }
        if (offsets.last() > FormatLimits.MAX_U32) {
            fail(BytecodeIssue.LAYOUT, "${functionContext(index, function)}: длина кода не помещается в u32")
        }
        return offsets
    }

    private fun verifyInstructions(module: BytecodeModule, index: Int, function: FunctionEntry, offsets: LongArray) {
        val codeLength = offsets.last()
        function.instructions.forEachIndexed { i, instruction ->
            val where = "${functionContext(index, function)}, +${offsets[i]} ${instruction.opcode}"
            if (!instruction.opcode.isAvailableIn(module.versionMajor, module.versionMinor)) {
                fail(BytecodeIssue.OPCODE, "$where: опкод недопустим в профиле ${module.versionMajor}.${module.versionMinor}")
            }
            when (instruction) {
                is Instruction.LoadConst -> if (instruction.constIndex !in module.constants.indices) {
                    fail(
                        BytecodeIssue.CONSTANT_INDEX,
                        "$where: индекс константы ${instruction.constIndex} вне пула из ${module.constants.size}",
                    )
                }
                is Instruction.LoadLocal -> checkSlot(instruction.slot, function, where)
                is Instruction.StoreLocal -> checkSlot(instruction.slot, function, where)
                is Instruction.Jump -> checkJumpTarget(instruction.target.toLong(), offsets, codeLength, where)
                is Instruction.JumpIfFalse -> checkJumpTarget(instruction.target.toLong(), offsets, codeLength, where)
                is Instruction.Call -> if (instruction.functionIndex !in module.functions.indices) {
                    fail(
                        BytecodeIssue.FUNCTION_INDEX,
                        "$where: индекс функции ${instruction.functionIndex} вне таблицы из ${module.functions.size}",
                    )
                }
                is Instruction.AllocObject -> {
                    checkClass(module, instruction.classIndex, where)
                    checkWritableClass(module, instruction.classIndex, where)
                }
                is Instruction.GetField -> checkField(module, instruction.classIndex, instruction.fieldIndex, where)
                is Instruction.SetField -> {
                    checkField(module, instruction.classIndex, instruction.fieldIndex, where)
                    checkWritableClass(module, instruction.classIndex, where)
                }
                Instruction.BindAppState -> if (module.events.appStateClassIndex == FormatLimits.NO_CLASS_INDEX) {
                    fail(BytecodeIssue.EVENT_TABLE, "$where: BIND_APP_STATE без AppState в EventTable")
                }
                else -> Unit
            }
        }
    }

    private fun checkWritableClass(module: BytecodeModule, classIndex: Int, where: String) {
        if (module.isPlatformProfile && classIndex < FormatLimits.PLATFORM_CLASS_COUNT) {
            fail(BytecodeIssue.PLATFORM_TYPE, "$where: встроенные объекты создаёт и изменяет только платформа")
        }
    }

    private fun checkClass(module: BytecodeModule, classIndex: Int, where: String): ClassEntry =
        module.classes.getOrNull(classIndex)
            ?: fail(BytecodeIssue.CLASS_INDEX, "$where: индекс класса $classIndex вне таблицы из ${module.classes.size}")

    private fun checkField(module: BytecodeModule, classIndex: Int, fieldIndex: Int, where: String) {
        val classEntry = checkClass(module, classIndex, where)
        if (fieldIndex !in classEntry.fields.indices) {
            fail(
                BytecodeIssue.FIELD_INDEX,
                "$where: поле #$fieldIndex вне класса '${classEntry.name}' из ${classEntry.fields.size} полей",
            )
        }
    }

    private fun checkSlot(slot: Int, function: FunctionEntry, where: String) {
        if (slot !in 0 until function.localCount) {
            fail(BytecodeIssue.LOCAL_INDEX, "$where: слот $slot вне local_count = ${function.localCount}")
        }
    }

    /** Цель — начало существующей инструкции этой же функции; конец кода инструкцией не является. */
    private fun checkJumpTarget(target: Long, offsets: LongArray, codeLength: Long, where: String) {
        if (target !in 0 until codeLength) {
            fail(BytecodeIssue.JUMP_TARGET, "$where: цель $target вне кода функции длиной $codeLength")
        }
        if (offsets.binarySearch(target, 0, offsets.size - 1) < 0) {
            fail(BytecodeIssue.JUMP_TARGET, "$where: цель $target указывает внутрь операнда, а не на начало инструкции")
        }
    }

    private fun returnModeOf(index: Int, function: FunctionEntry): ReturnMode {
        val hasValueReturn = function.instructions.any { it is Instruction.Return }
        val hasVoidReturn = function.instructions.any { it is Instruction.ReturnVoid }
        return when {
            hasValueReturn && hasVoidReturn -> fail(
                BytecodeIssue.RETURN,
                "${functionContext(index, function)}: смешаны RETURN и RETURN_VOID (в том числе в недостижимом коде)",
            )
            hasValueReturn -> ReturnMode.VALUE
            hasVoidReturn -> ReturnMode.VOID
            else -> ReturnMode.NONE
        }
    }

    /**
     * Обход графа управления от первой инструкции с высотой 0. Каждая инструкция получает
     * входную высоту при первом достижении; повторный приход с другой высотой — конфликт слияния.
     * Недостижимым инструкциям высота не назначается: для них достаточно структурных проверок.
     */
    private fun verifyStackHeights(
        module: BytecodeModule,
        index: Int,
        function: FunctionEntry,
        offsets: LongArray,
        returnModes: List<ReturnMode>,
    ) {
        val instructions = function.instructions
        val heights = IntArray(instructions.size) { UNREACHED }
        val queue = ArrayDeque<Int>()
        heights[0] = 0
        queue.addLast(0)

        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            val instruction = instructions[i]
            val height = heights[i]
            val where = "${functionContext(index, function)}, +${offsets[i]} ${instruction.opcode}"

            val effect = stackEffect(instruction, module, returnModes)
            if (height < effect.required) {
                fail(
                    BytecodeIssue.STACK_UNDERFLOW,
                    "$where: нужно ${effect.required} значений на стеке, есть $height",
                )
            }
            when (instruction) {
                Instruction.Return -> if (height != 1) {
                    fail(BytecodeIssue.RETURN, "$where: RETURN требует ровно 1 значение на стеке, есть $height")
                }
                Instruction.ReturnVoid -> if (height != 0) {
                    fail(BytecodeIssue.RETURN, "$where: RETURN_VOID требует пустой стек, есть $height")
                }
                else -> Unit
            }

            val outHeight = height - effect.required + effect.produced
            for (successor in successors(instruction, i, offsets, effect)) {
                if (successor == instructions.size) {
                    fail(BytecodeIssue.FALLOFF, "$where: выполнение достигает конца функции без возврата")
                }
                when (heights[successor]) {
                    UNREACHED -> {
                        heights[successor] = outHeight
                        queue.addLast(successor)
                    }
                    outHeight -> Unit
                    else -> fail(
                        BytecodeIssue.STACK_JOIN,
                        "${functionContext(index, function)}, +${offsets[successor]}: в точку слияния приходят " +
                            "высоты стека ${heights[successor]} и $outHeight",
                    )
                }
            }
        }
    }

    private class StackEffect(val required: Int, val produced: Int, val terminal: Boolean = false)

    private fun stackEffect(
        instruction: Instruction,
        module: BytecodeModule,
        returnModes: List<ReturnMode>,
    ): StackEffect = when (instruction) {
        is Instruction.LoadConst, is Instruction.LoadLocal -> StackEffect(0, 1)
        is Instruction.StoreLocal, Instruction.Print, Instruction.Println, Instruction.Pop -> StackEffect(1, 0)
        Instruction.Add, Instruction.Sub, Instruction.Mul, Instruction.Div, Instruction.Mod, Instruction.Concat,
        Instruction.CmpEq, Instruction.CmpNe, Instruction.CmpLt, Instruction.CmpGt, Instruction.CmpLe, Instruction.CmpGe,
        -> StackEffect(2, 1)
        Instruction.Neg, Instruction.Not -> StackEffect(1, 1)
        is Instruction.Jump -> StackEffect(0, 0)
        is Instruction.JumpIfFalse -> StackEffect(1, 0)
        is Instruction.Call -> {
            val callee = module.functions[instruction.functionIndex]
            when (returnModes[instruction.functionIndex]) {
                ReturnMode.VALUE -> StackEffect(callee.paramCount, 1)
                ReturnMode.VOID -> StackEffect(callee.paramCount, 0)
                ReturnMode.NONE -> StackEffect(callee.paramCount, 0, terminal = true)
            }
        }
        Instruction.Return -> StackEffect(1, 0, terminal = true)
        Instruction.ReturnVoid -> StackEffect(0, 0, terminal = true)
        is Instruction.AllocObject -> StackEffect(0, 1)
        is Instruction.GetField -> StackEffect(1, 1)
        is Instruction.SetField -> StackEffect(2, 0)
        else -> StackEffect(
            checkNotNull(PlatformAbi.stackArguments(instruction.opcode)) { "неизвестный эффект стека ${instruction.opcode}" },
            if (instruction == Instruction.BindAppState) 0 else 1,
        )
    }

    private fun successors(instruction: Instruction, index: Int, offsets: LongArray, effect: StackEffect): List<Int> {
        if (effect.terminal) return emptyList()
        return when (instruction) {
            is Instruction.Jump -> listOf(indexOfOffset(offsets, instruction.target))
            is Instruction.JumpIfFalse -> listOf(indexOfOffset(offsets, instruction.target), index + 1)
            else -> listOf(index + 1)
        }
    }

    private fun indexOfOffset(offsets: LongArray, target: Int): Int = offsets.binarySearch(target.toLong(), 0, offsets.size - 1)

    private fun functionContext(index: Int, function: FunctionEntry) = "функция #$index '${function.name}'"

    private fun fail(issue: BytecodeIssue, message: String): Nothing = throw BytecodeFormatException(issue, message)

    private const val UNREACHED = -1
}
