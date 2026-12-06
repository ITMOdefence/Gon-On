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
  19: String "main"
  20: String "1700000000000"
  21: String ""
  22: Int32 0
  23: Int32 33
  24: String "\t1700000000001\t\t"
  25: String "\t-8\t9000\t12\t8765\t00ff"
  26: Int32 1
  27: String "1700000000002"
  28: String "\t"
  29: String "deathboobs-example.txt"
  30: String "sessionId="
  31: String "firstDetectionId="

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

.function main(params=0, locals=7)  ; entry point
  0000: LOAD_CONST 20
  0003: DB_START_SESSION
  0004: STORE_LOCAL 0
  0006: LOAD_LOCAL 0
  0008: GET_FIELD 11 0  ; TextResult.ok
  0013: NOT
  0014: JUMP_IF_FALSE 0028
  0019: LOAD_LOCAL 0
  0021: GET_FIELD 11 2  ; TextResult.errorMessage
  0026: PRINTLN
  0027: RETURN_VOID
  0028: LOAD_CONST 21
  0031: STORE_LOCAL 1
  0033: LOAD_CONST 22
  0036: STORE_LOCAL 2
  0038: LOAD_LOCAL 2
  0040: LOAD_CONST 23
  0043: CMP_LT
  0044: JUMP_IF_FALSE 0130
  0049: LOAD_LOCAL 0
  0051: GET_FIELD 11 3  ; TextResult.value
  0056: LOAD_CONST 24
  0059: CONCAT
  0060: LOAD_LOCAL 2
  0062: FORMAT_INT
  0063: CONCAT
  0064: LOAD_CONST 25
  0067: CONCAT
  0068: STORE_LOCAL 3
  0070: LOAD_LOCAL 3
  0072: DB_SAVE_DETECTION
  0073: STORE_LOCAL 4
  0075: LOAD_LOCAL 4
  0077: GET_FIELD 11 0  ; TextResult.ok
  0082: NOT
  0083: JUMP_IF_FALSE 0097
  0088: LOAD_LOCAL 4
  0090: GET_FIELD 11 2  ; TextResult.errorMessage
  0095: PRINTLN
  0096: RETURN_VOID
  0097: LOAD_LOCAL 2
  0099: LOAD_CONST 22
  0102: CMP_EQ
  0103: JUMP_IF_FALSE 0117
  0108: LOAD_LOCAL 4
  0110: GET_FIELD 11 3  ; TextResult.value
  0115: STORE_LOCAL 1
  0117: LOAD_LOCAL 2
  0119: LOAD_CONST 26
  0122: ADD
  0123: STORE_LOCAL 2
  0125: JUMP 0038
  0130: LOAD_CONST 27
  0133: LOAD_LOCAL 0
  0135: GET_FIELD 11 3  ; TextResult.value
  0140: DB_FINISH_SESSION
  0141: STORE_LOCAL 5
  0143: LOAD_LOCAL 5
  0145: GET_FIELD 5 0  ; Status.ok
  0150: NOT
  0151: JUMP_IF_FALSE 0165
  0156: LOAD_LOCAL 5
  0158: GET_FIELD 5 2  ; Status.errorMessage
  0163: PRINTLN
  0164: RETURN_VOID
  0165: LOAD_LOCAL 0
  0167: GET_FIELD 11 3  ; TextResult.value
  0172: LOAD_CONST 28
  0175: CONCAT
  0176: LOAD_LOCAL 1
  0178: CONCAT
  0179: LOAD_CONST 29
  0182: WRITE_TEXT
  0183: STORE_LOCAL 6
  0185: LOAD_LOCAL 6
  0187: GET_FIELD 5 0  ; Status.ok
  0192: NOT
  0193: JUMP_IF_FALSE 0207
  0198: LOAD_LOCAL 6
  0200: GET_FIELD 5 2  ; Status.errorMessage
  0205: PRINTLN
  0206: RETURN_VOID
  0207: LOAD_CONST 30
  0210: LOAD_LOCAL 0
  0212: GET_FIELD 11 3  ; TextResult.value
  0217: CONCAT
  0218: PRINTLN
  0219: LOAD_CONST 31
  0222: LOAD_LOCAL 1
  0224: CONCAT
  0225: PRINTLN
  0226: RETURN_VOID

