; AppLang bytecode disassembly
; version 3.2

.constants
  0: String "WindowRef"
  1: String "ListenerRef"
  2: String "ConnectionRef"
  3: String "PhotoRef"
  4: String "Location"
  5: String "latitudeE6"
  6: String "longitudeE6"
  7: String "Status"
  8: String "ok"
  9: String "errorCode"
  10: String "errorMessage"
  11: String "WindowResult"
  12: String "value"
  13: String "ListenerResult"
  14: String "ConnectionResult"
  15: String "PhotoResult"
  16: String "LocationResult"
  17: String "TextResult"
  18: String "IntResult"
  19: String "printRows"
  20: String "printHistory"
  21: String "main"
  22: Int32 1
  23: String "\n"
  24: String ""
  25: Bool false
  26: Bool true
  27: Int32 0
  28: String "page "
  29: String " next="
  30: String "deathboobs-example.txt"
  31: String "\t"
  32: String "Invalid example IDs"
  33: String "session="
  34: String "firstDetection="

.class WindowRef  ; class 0

.class ListenerRef  ; class 1

.class ConnectionRef  ; class 2

.class PhotoRef  ; class 3

.class Location  ; class 4
  field 0: latitudeE6 Int
  field 1: longitudeE6 Int

.class Status  ; class 5
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String

.class WindowResult  ; class 6
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value WindowRef

.class ListenerResult  ; class 7
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value ListenerRef

.class ConnectionResult  ; class 8
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value ConnectionRef

.class PhotoResult  ; class 9
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value PhotoRef

.class LocationResult  ; class 10
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value Location

.class TextResult  ; class 11
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value String

.class IntResult  ; class 12
  field 0: ok Bool
  field 1: errorCode Int
  field 2: errorMessage String
  field 3: value Int

.events state=65535

.function printRows(params=1, locals=3)
  0000: LOAD_CONST 22
  0003: STORE_LOCAL 1
  0005: LOAD_LOCAL 1
  0007: LOAD_CONST 23
  0010: LOAD_LOCAL 0
  0012: GET_TEXT_FIELD
  0013: STORE_LOCAL 2
  0015: LOAD_LOCAL 2
  0017: GET_FIELD 11 0  ; TextResult.ok
  0022: JUMP_IF_FALSE 0043
  0027: LOAD_LOCAL 2
  0029: GET_FIELD 11 3  ; TextResult.value
  0034: LOAD_CONST 24
  0037: CMP_NE
  0038: JUMP 0046
  0043: LOAD_CONST 25
  0046: JUMP_IF_FALSE 0082
  0051: LOAD_LOCAL 2
  0053: GET_FIELD 11 3  ; TextResult.value
  0058: PRINTLN
  0059: LOAD_LOCAL 1
  0061: LOAD_CONST 22
  0064: ADD
  0065: STORE_LOCAL 1
  0067: LOAD_LOCAL 1
  0069: LOAD_CONST 23
  0072: LOAD_LOCAL 0
  0074: GET_TEXT_FIELD
  0075: STORE_LOCAL 2
  0077: JUMP 0015
  0082: RETURN_VOID

.function printHistory(params=1, locals=6)
  0000: LOAD_CONST 24
  0003: STORE_LOCAL 1
  0005: LOAD_CONST 22
  0008: STORE_LOCAL 2
  0010: LOAD_CONST 26
  0013: STORE_LOCAL 3
  0015: LOAD_LOCAL 3
  0017: JUMP_IF_FALSE 0149
  0022: LOAD_LOCAL 1
  0024: LOAD_LOCAL 0
  0026: DB_SESSION_HISTORY
  0027: STORE_LOCAL 4
  0029: LOAD_LOCAL 4
  0031: GET_FIELD 11 0  ; TextResult.ok
  0036: NOT
  0037: JUMP_IF_FALSE 0051
  0042: LOAD_LOCAL 4
  0044: GET_FIELD 11 2  ; TextResult.errorMessage
  0049: PRINTLN
  0050: RETURN_VOID
  0051: LOAD_CONST 27
  0054: LOAD_CONST 23
  0057: LOAD_LOCAL 4
  0059: GET_FIELD 11 3  ; TextResult.value
  0064: GET_TEXT_FIELD
  0065: STORE_LOCAL 5
  0067: LOAD_LOCAL 5
  0069: GET_FIELD 11 0  ; TextResult.ok
  0074: NOT
  0075: JUMP_IF_FALSE 0089
  0080: LOAD_LOCAL 5
  0082: GET_FIELD 11 2  ; TextResult.errorMessage
  0087: PRINTLN
  0088: RETURN_VOID
  0089: LOAD_CONST 28
  0092: LOAD_LOCAL 2
  0094: FORMAT_INT
  0095: CONCAT
  0096: LOAD_CONST 29
  0099: CONCAT
  0100: LOAD_LOCAL 5
  0102: GET_FIELD 11 3  ; TextResult.value
  0107: CONCAT
  0108: PRINTLN
  0109: LOAD_LOCAL 4
  0111: GET_FIELD 11 3  ; TextResult.value
  0116: CALL 0
  0119: LOAD_LOCAL 5
  0121: GET_FIELD 11 3  ; TextResult.value
  0126: STORE_LOCAL 1
  0128: LOAD_LOCAL 1
  0130: LOAD_CONST 24
  0133: CMP_NE
  0134: STORE_LOCAL 3
  0136: LOAD_LOCAL 2
  0138: LOAD_CONST 22
  0141: ADD
  0142: STORE_LOCAL 2
  0144: JUMP 0015
  0149: RETURN_VOID

.function main(params=0, locals=5)  ; entry point
  0000: LOAD_CONST 30
  0003: READ_TEXT
  0004: STORE_LOCAL 0
  0006: LOAD_LOCAL 0
  0008: GET_FIELD 11 0  ; TextResult.ok
  0013: NOT
  0014: JUMP_IF_FALSE 0028
  0019: LOAD_LOCAL 0
  0021: GET_FIELD 11 2  ; TextResult.errorMessage
  0026: PRINTLN
  0027: RETURN_VOID
  0028: LOAD_CONST 27
  0031: LOAD_CONST 31
  0034: LOAD_LOCAL 0
  0036: GET_FIELD 11 3  ; TextResult.value
  0041: GET_TEXT_FIELD
  0042: STORE_LOCAL 1
  0044: LOAD_CONST 22
  0047: LOAD_CONST 31
  0050: LOAD_LOCAL 0
  0052: GET_FIELD 11 3  ; TextResult.value
  0057: GET_TEXT_FIELD
  0058: STORE_LOCAL 2
  0060: LOAD_LOCAL 1
  0062: GET_FIELD 11 0  ; TextResult.ok
  0067: NOT
  0068: JUMP_IF_FALSE 0081
  0073: LOAD_CONST 26
  0076: JUMP 0089
  0081: LOAD_LOCAL 2
  0083: GET_FIELD 11 0  ; TextResult.ok
  0088: NOT
  0089: JUMP_IF_FALSE 0099
  0094: LOAD_CONST 32
  0097: PRINTLN
  0098: RETURN_VOID
  0099: LOAD_LOCAL 1
  0101: GET_FIELD 11 3  ; TextResult.value
  0106: DB_GET_SESSION
  0107: STORE_LOCAL 3
  0109: LOAD_LOCAL 3
  0111: GET_FIELD 11 0  ; TextResult.ok
  0116: NOT
  0117: JUMP_IF_FALSE 0131
  0122: LOAD_LOCAL 3
  0124: GET_FIELD 11 2  ; TextResult.errorMessage
  0129: PRINTLN
  0130: RETURN_VOID
  0131: LOAD_CONST 33
  0134: LOAD_LOCAL 3
  0136: GET_FIELD 11 3  ; TextResult.value
  0141: CONCAT
  0142: PRINTLN
  0143: LOAD_LOCAL 2
  0145: GET_FIELD 11 3  ; TextResult.value
  0150: DB_GET_DETECTION
  0151: STORE_LOCAL 4
  0153: LOAD_LOCAL 4
  0155: GET_FIELD 11 0  ; TextResult.ok
  0160: NOT
  0161: JUMP_IF_FALSE 0175
  0166: LOAD_LOCAL 4
  0168: GET_FIELD 11 2  ; TextResult.errorMessage
  0173: PRINTLN
  0174: RETURN_VOID
  0175: LOAD_CONST 34
  0178: LOAD_LOCAL 4
  0180: GET_FIELD 11 3  ; TextResult.value
  0185: CONCAT
  0186: PRINTLN
  0187: LOAD_LOCAL 1
  0189: GET_FIELD 11 3  ; TextResult.value
  0194: CALL 1
  0197: RETURN_VOID

