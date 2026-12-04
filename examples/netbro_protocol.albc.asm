; AppLang bytecode disassembly
; version 3.1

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
  19: String "AppState"
  20: String "nextRequest"
  21: String "AppState.init"
  22: String "requestSnapshot"
  23: String "main"
  24: String "onNetBroUpdate"
  25: String "onNetBroResyncRequired"
  26: Int32 0
  27: Int32 1
  28: String "snapshot-"
  29: String "{\"type\":\"join\",\"request_id\":\""
  30: String "\",\"invite\":\"demo-invite\"}"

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

.class AppState  ; class 13
  field 0: nextRequest Int

.events state=13
  event 5: function 3
  event 6: function 4

.function AppState.init(params=1, locals=1)
  0000: LOAD_LOCAL 0
  0002: LOAD_CONST 26
  0005: SET_FIELD 13 0  ; AppState.nextRequest
  0010: RETURN_VOID

.function requestSnapshot(params=1, locals=3)
  0000: LOAD_LOCAL 0
  0002: LOAD_LOCAL 0
  0004: GET_FIELD 13 0  ; AppState.nextRequest
  0009: LOAD_CONST 27
  0012: ADD
  0013: SET_FIELD 13 0  ; AppState.nextRequest
  0018: LOAD_CONST 28
  0021: LOAD_LOCAL 0
  0023: GET_FIELD 13 0  ; AppState.nextRequest
  0028: FORMAT_INT
  0029: CONCAT
  0030: STORE_LOCAL 1
  0032: LOAD_CONST 29
  0035: LOAD_LOCAL 1
  0037: CONCAT
  0038: LOAD_CONST 30
  0041: CONCAT
  0042: NETBRO_PUBLISH
  0043: STORE_LOCAL 2
  0045: LOAD_LOCAL 2
  0047: GET_FIELD 5 0  ; Status.ok
  0052: NOT
  0053: JUMP_IF_FALSE 0066
  0058: LOAD_LOCAL 2
  0060: GET_FIELD 5 2  ; Status.errorMessage
  0065: PRINTLN
  0066: RETURN_VOID

.function main(params=0, locals=3)  ; entry point
  0000: ALLOC_OBJECT 13  ; AppState
  0003: STORE_LOCAL 2
  0005: LOAD_LOCAL 2
  0007: CALL 0
  0010: LOAD_LOCAL 2
  0012: STORE_LOCAL 0
  0014: LOAD_LOCAL 0
  0016: BIND_APP_STATE
  0017: NETBRO_SUBSCRIBE
  0018: STORE_LOCAL 1
  0020: LOAD_LOCAL 1
  0022: GET_FIELD 5 0  ; Status.ok
  0027: JUMP_IF_FALSE 0042
  0032: LOAD_LOCAL 0
  0034: CALL 1
  0037: JUMP 0050
  0042: LOAD_LOCAL 1
  0044: GET_FIELD 5 2  ; Status.errorMessage
  0049: PRINTLN
  0050: RETURN_VOID

.function onNetBroUpdate(params=2, locals=2)
  0000: LOAD_LOCAL 1
  0002: PRINTLN
  0003: RETURN_VOID

.function onNetBroResyncRequired(params=1, locals=1)
  0000: LOAD_LOCAL 0
  0002: CALL 1
  0005: RETURN_VOID

