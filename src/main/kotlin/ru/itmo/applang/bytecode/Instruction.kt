package ru.itmo.applang.bytecode

/**
 * Инструкция байткода в типобезопасном (не сыром байтовом) виде.
 * Ровно один подкласс на опкод — упрощает и codegen, и disassembler, и юнит-тесты
 * (ожидаемая последовательность инструкций читается как обычный список объектов Kotlin).
 *
 * `byteSize` — точный размер инструкции в закодированном виде (1 байт опкода + операнды),
 * используется при разрешении меток переходов в byte-offset'ы (см. codegen/Labels.kt). Берётся из
 * [Opcode.byteSize] — единого источника длин для writer, reader, меток и верификатора.
 */
sealed class Instruction(val opcode: Opcode) {
    val byteSize: Int get() = opcode.byteSize

    data class LoadConst(val constIndex: Int) : Instruction(Opcode.LOAD_CONST)

    data class LoadLocal(val slot: Int) : Instruction(Opcode.LOAD_LOCAL)

    data class StoreLocal(val slot: Int) : Instruction(Opcode.STORE_LOCAL)

    data object Add : Instruction(Opcode.ADD)
    data object Sub : Instruction(Opcode.SUB)
    data object Mul : Instruction(Opcode.MUL)
    data object Div : Instruction(Opcode.DIV)
    data object Mod : Instruction(Opcode.MOD)
    data object Neg : Instruction(Opcode.NEG)
    data object Concat : Instruction(Opcode.CONCAT)

    data object CmpEq : Instruction(Opcode.CMP_EQ)
    data object CmpNe : Instruction(Opcode.CMP_NE)
    data object CmpLt : Instruction(Opcode.CMP_LT)
    data object CmpGt : Instruction(Opcode.CMP_GT)
    data object CmpLe : Instruction(Opcode.CMP_LE)
    data object CmpGe : Instruction(Opcode.CMP_GE)

    data object Not : Instruction(Opcode.NOT)

    /** [target] — абсолютный byte-offset внутри code-секции функции (не индекс инструкции). */
    data class Jump(val target: Int) : Instruction(Opcode.JUMP)

    data class JumpIfFalse(val target: Int) : Instruction(Opcode.JUMP_IF_FALSE)

    data class Call(val functionIndex: Int) : Instruction(Opcode.CALL)

    data object Return : Instruction(Opcode.RETURN)
    data object ReturnVoid : Instruction(Opcode.RETURN_VOID)

    data object Print : Instruction(Opcode.PRINT)
    data object Println : Instruction(Opcode.PRINTLN)

    data object Pop : Instruction(Opcode.POP)

    /** Профиль 2.0: создать экземпляр класса со служебными NULL-полями; конструктор не вызывается. */
    data class AllocObject(val classIndex: Int) : Instruction(Opcode.ALLOC_OBJECT)

    /** Профиль 2.0: `[receiver] -> [value]`, receiver обязан быть экземпляром именно [classIndex]. */
    data class GetField(val classIndex: Int, val fieldIndex: Int) : Instruction(Opcode.GET_FIELD)

    /** Профиль 2.0: `[receiver, value] -> []`, значение должно соответствовать объявленному типу поля. */
    data class SetField(val classIndex: Int, val fieldIndex: Int) : Instruction(Opcode.SET_FIELD)
    /** Профиль 3.0: отдельная инструкция для каждой платформенной операции. */
    data object OpenWindow : Instruction(Opcode.OPEN_WINDOW)
    data object SetText : Instruction(Opcode.SET_TEXT)
    data object AddButton : Instruction(Opcode.ADD_BUTTON)
    data object AddTextInput : Instruction(Opcode.ADD_TEXT_INPUT)
    data object GetText : Instruction(Opcode.GET_TEXT)
    data object DrawImage : Instruction(Opcode.DRAW_IMAGE)
    data object DrawMarker : Instruction(Opcode.DRAW_MARKER)
    data object Listen : Instruction(Opcode.LISTEN)
    data object Connect : Instruction(Opcode.CONNECT)
    data object SendText : Instruction(Opcode.SEND_TEXT)
    data object CloseConnection : Instruction(Opcode.CLOSE_CONNECTION)
    data object CloseListener : Instruction(Opcode.CLOSE_LISTENER)
    data object CapturePhoto : Instruction(Opcode.CAPTURE_PHOTO)
    data object UploadPhoto : Instruction(Opcode.UPLOAD_PHOTO)
    data object GetDeviceLocation : Instruction(Opcode.GET_DEVICE_LOCATION)
    data object ReleasePhoto : Instruction(Opcode.RELEASE_PHOTO)
    data object ReadText : Instruction(Opcode.READ_TEXT)
    data object WriteText : Instruction(Opcode.WRITE_TEXT)
    data object FormatInt : Instruction(Opcode.FORMAT_INT)
    data object ParseInt : Instruction(Opcode.PARSE_INT)
    data object GetTextField : Instruction(Opcode.GET_TEXT_FIELD)
    data object BindAppState : Instruction(Opcode.BIND_APP_STATE)
    data object NetBroSubscribe : Instruction(Opcode.NETBRO_SUBSCRIBE)
    data object NetBroPublish : Instruction(Opcode.NETBRO_PUBLISH)

    data object DbStartSession : Instruction(Opcode.DB_START_SESSION)
    data object DbGetSession : Instruction(Opcode.DB_GET_SESSION)
    data object DbFinishSession : Instruction(Opcode.DB_FINISH_SESSION)
    data object DbSaveDetection : Instruction(Opcode.DB_SAVE_DETECTION)
    data object DbGetDetection : Instruction(Opcode.DB_GET_DETECTION)
    data object DbSessionHistory : Instruction(Opcode.DB_SESSION_HISTORY)
    data object DbDetectionsBetween : Instruction(Opcode.DB_DETECTIONS_BETWEEN)
    data object DbRegisterParticipant : Instruction(Opcode.DB_REGISTER_PARTICIPANT)
    data object DbGetParticipant : Instruction(Opcode.DB_GET_PARTICIPANT)
    data object DbFindParticipant : Instruction(Opcode.DB_FIND_PARTICIPANT)
    data object DbListParticipants : Instruction(Opcode.DB_LIST_PARTICIPANTS)
    data object DbCreateGroup : Instruction(Opcode.DB_CREATE_GROUP)
    data object DbUpdateGroup : Instruction(Opcode.DB_UPDATE_GROUP)
    data object DbCloseGroup : Instruction(Opcode.DB_CLOSE_GROUP)
    data object DbGetGroup : Instruction(Opcode.DB_GET_GROUP)
    data object DbGetMapSettings : Instruction(Opcode.DB_GET_MAP_SETTINGS)
    data object DbListGroups : Instruction(Opcode.DB_LIST_GROUPS)
    data object DbAddGroupMember : Instruction(Opcode.DB_ADD_GROUP_MEMBER)
    data object DbLeaveGroup : Instruction(Opcode.DB_LEAVE_GROUP)
    data object DbGetGroupMembership : Instruction(Opcode.DB_GET_GROUP_MEMBERSHIP)
    data object DbListGroupMembers : Instruction(Opcode.DB_LIST_GROUP_MEMBERS)
    data object DbCreateInvitation : Instruction(Opcode.DB_CREATE_INVITATION)
    data object DbRevokeInvitation : Instruction(Opcode.DB_REVOKE_INVITATION)
    data object DbGetInvitation : Instruction(Opcode.DB_GET_INVITATION)
    data object DbFindInvitation : Instruction(Opcode.DB_FIND_INVITATION)
    data object DbJoinGroupByInvitation : Instruction(Opcode.DB_JOIN_GROUP_BY_INVITATION)
    data object DbSaveGroupDetection : Instruction(Opcode.DB_SAVE_GROUP_DETECTION)
    data object DbGetGroupDetection : Instruction(Opcode.DB_GET_GROUP_DETECTION)
    data object DbGetMapPoint : Instruction(Opcode.DB_GET_MAP_POINT)
    data object DbListGroupPoints : Instruction(Opcode.DB_LIST_GROUP_POINTS)
    data object DbReadMapSnapshot : Instruction(Opcode.DB_READ_MAP_SNAPSHOT)
    data object DbGetOperationResult : Instruction(Opcode.DB_GET_OPERATION_RESULT)
    data object ConnectionKey : Instruction(Opcode.CONNECTION_KEY)
    data object ConnectionByKey : Instruction(Opcode.CONNECTION_BY_KEY)
    data object UnixTimeMs : Instruction(Opcode.UNIX_TIME_MS)
    data object Sha256 : Instruction(Opcode.SHA256)
    data object HmacSha256 : Instruction(Opcode.HMAC_SHA256)
    data object Utf8Size : Instruction(Opcode.UTF8_SIZE)
    data object CompareUnsigned : Instruction(Opcode.COMPARE_UNSIGNED)
    data object ValidateField : Instruction(Opcode.VALIDATE_FIELD)
    data object ValidateHex : Instruction(Opcode.VALIDATE_HEX)
    data object CheckTimestamp : Instruction(Opcode.CHECK_TIMESTAMP)
    data object DbSaveGroupDetectionGeo : Instruction(Opcode.DB_SAVE_GROUP_DETECTION_GEO)
    data object DbReadMapSnapshotGeo : Instruction(Opcode.DB_READ_MAP_SNAPSHOT_GEO)
    data object DbReplayLegacyGroupDetection : Instruction(Opcode.DB_REPLAY_LEGACY_GROUP_DETECTION)
    data object GetDeviceHeading : Instruction(Opcode.GET_DEVICE_HEADING)
    data object DrawMap : Instruction(Opcode.DRAW_MAP)
    data object SetAppTimer : Instruction(Opcode.SET_APP_TIMER)
    data object DbReplayOperation : Instruction(Opcode.DB_REPLAY_OPERATION)
}
