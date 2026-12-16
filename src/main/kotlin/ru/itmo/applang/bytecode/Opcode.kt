package ru.itmo.applang.bytecode

/**
 * Единственный source of truth для нумерации опкодов стековой машины Gon&On.
 * Таблица в docs/BYTECODE_SPEC.md должна дословно соответствовать этому файлу — при добавлении
 * или изменении опкода обновляй оба места в одном коммите.
 *
 * Диапазон 0x01-0x3F зарезервирован за v1. Профиль 2.0 добавляет ровно 0x40-0x42, не меняя
 * семантику кодов v1; 3.0 добавляет 0x50–0x65, 3.1 — 0x66–0x67, 3.2 — 0x68–0x6E, 3.3 — 0x6F–0x88.
 */
enum class Opcode(
    val code: Int,
    val operandBytes: Int = 0,
    val sinceVersionMajor: Int = 1,
    val sinceVersionMinor: Int = BytecodeModule.VERSION_MINOR,
) {
    LOAD_CONST(0x01, operandBytes = 2),
    LOAD_LOCAL(0x02, operandBytes = 1),
    STORE_LOCAL(0x03, operandBytes = 1),

    ADD(0x04),
    SUB(0x05),
    MUL(0x06),
    DIV(0x07),
    MOD(0x08),
    NEG(0x09),
    CONCAT(0x0A),

    CMP_EQ(0x0B),
    CMP_NE(0x0C),
    CMP_LT(0x0D),
    CMP_GT(0x0E),
    CMP_LE(0x0F),
    CMP_GE(0x10),

    NOT(0x11),

    JUMP(0x12, operandBytes = 4),
    JUMP_IF_FALSE(0x13, operandBytes = 4),

    CALL(0x14, operandBytes = 2),
    RETURN(0x15),
    RETURN_VOID(0x16),

    PRINT(0x17),
    PRINTLN(0x18),

    POP(0x19),

    // Профиль 2.0 (docs/backlog/bytecode-contract.md §7.2). В файле 1.0 эти коды отклоняются.
    ALLOC_OBJECT(0x40, operandBytes = 2, sinceVersionMajor = 2),
    GET_FIELD(0x41, operandBytes = 4, sinceVersionMajor = 2),
    SET_FIELD(0x42, operandBytes = 4, sinceVersionMajor = 2),

    // Платформенный профиль 3.0 (docs/PLATFORM_CONTRACT.md §3.2).
    OPEN_WINDOW(0x50, sinceVersionMajor = 3),
    SET_TEXT(0x51, sinceVersionMajor = 3),
    ADD_BUTTON(0x52, sinceVersionMajor = 3),
    ADD_TEXT_INPUT(0x53, sinceVersionMajor = 3),
    GET_TEXT(0x54, sinceVersionMajor = 3),
    DRAW_IMAGE(0x55, sinceVersionMajor = 3),
    DRAW_MARKER(0x56, sinceVersionMajor = 3),
    LISTEN(0x57, sinceVersionMajor = 3),
    CONNECT(0x58, sinceVersionMajor = 3),
    SEND_TEXT(0x59, sinceVersionMajor = 3),
    CLOSE_CONNECTION(0x5A, sinceVersionMajor = 3),
    CLOSE_LISTENER(0x5B, sinceVersionMajor = 3),
    CAPTURE_PHOTO(0x5C, sinceVersionMajor = 3),
    UPLOAD_PHOTO(0x5D, sinceVersionMajor = 3),
    GET_DEVICE_LOCATION(0x5E, sinceVersionMajor = 3),
    RELEASE_PHOTO(0x5F, sinceVersionMajor = 3),
    READ_TEXT(0x60, sinceVersionMajor = 3),
    WRITE_TEXT(0x61, sinceVersionMajor = 3),
    FORMAT_INT(0x62, sinceVersionMajor = 3),
    PARSE_INT(0x63, sinceVersionMajor = 3),
    GET_TEXT_FIELD(0x64, sinceVersionMajor = 3),
    BIND_APP_STATE(0x65, sinceVersionMajor = 3),

    NETBRO_SUBSCRIBE(0x66, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.NETBRO_VERSION_MINOR),
    NETBRO_PUBLISH(0x67, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.NETBRO_VERSION_MINOR),

    DB_START_SESSION(0x68, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_GET_SESSION(0x69, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_FINISH_SESSION(0x6A, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_SAVE_DETECTION(0x6B, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_GET_DETECTION(0x6C, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_SESSION_HISTORY(0x6D, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_DETECTIONS_BETWEEN(0x6E, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.DEATHBOOBS_VERSION_MINOR),
    DB_REGISTER_PARTICIPANT(0x6F, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_PARTICIPANT(0x70, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_FIND_PARTICIPANT(0x71, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_LIST_PARTICIPANTS(0x72, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_CREATE_GROUP(0x73, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_UPDATE_GROUP(0x74, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_CLOSE_GROUP(0x75, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_GROUP(0x76, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_MAP_SETTINGS(0x77, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_LIST_GROUPS(0x78, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_ADD_GROUP_MEMBER(0x79, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_LEAVE_GROUP(0x7A, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_GROUP_MEMBERSHIP(0x7B, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_LIST_GROUP_MEMBERS(0x7C, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_CREATE_INVITATION(0x7D, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_REVOKE_INVITATION(0x7E, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_INVITATION(0x7F, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_FIND_INVITATION(0x80, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_JOIN_GROUP_BY_INVITATION(0x81, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_SAVE_GROUP_DETECTION(0x82, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_GROUP_DETECTION(0x83, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_MAP_POINT(0x84, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_LIST_GROUP_POINTS(0x85, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_READ_MAP_SNAPSHOT(0x86, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_GET_OPERATION_RESULT(0x87, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    DB_REPLAY_OPERATION(0x88, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GROUPS_VERSION_MINOR),
    CONNECTION_KEY(0x89, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    CONNECTION_BY_KEY(0x8A, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    UNIX_TIME_MS(0x8B, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    SHA256(0x8C, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    HMAC_SHA256(0x8D, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    UTF8_SIZE(0x8E, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    COMPARE_UNSIGNED(0x8F, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    VALIDATE_FIELD(0x90, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    VALIDATE_HEX(0x91, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    CHECK_TIMESTAMP(0x92, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.SERVER_VERSION_MINOR),
    DB_SAVE_GROUP_DETECTION_GEO(0x93, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GEO_VERSION_MINOR),
    DB_READ_MAP_SNAPSHOT_GEO(0x94, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GEO_VERSION_MINOR),
    DB_REPLAY_LEGACY_GROUP_DETECTION(0x95, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GEO_VERSION_MINOR),
    GET_DEVICE_HEADING(0x96, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GEO_VERSION_MINOR),
    DRAW_MAP(0x97, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GEO_VERSION_MINOR),
    SET_APP_TIMER(0x98, sinceVersionMajor = 3, sinceVersionMinor = BytecodeModule.GEO_VERSION_MINOR),
    ;

    fun isAvailableIn(major: Int, minor: Int): Boolean =
        major > sinceVersionMajor || (major == sinceVersionMajor && minor >= sinceVersionMinor)

    /** Полная длина закодированной инструкции: байт опкода и операнды фиксированной ширины. */
    val byteSize: Int get() = 1 + operandBytes

    companion object {
        private val byCode = entries.associateBy { it.code }

        /** Опкод по его байту или null для неназначенного кода — неизвестный опкод не трактуется как noop. */
        fun fromCodeOrNull(code: Int): Opcode? = byCode[code]
    }
}
