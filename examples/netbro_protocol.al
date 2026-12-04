class AppState {
    var nextRequest: Int = 0;
}

fun requestSnapshot(state: AppState) {
    state.nextRequest = state.nextRequest + 1;
    val requestId = "snapshot-" + formatInt(state.nextRequest);
    val result = netbroPublish("{\"type\":\"join\",\"request_id\":\"" + requestId + "\",\"invite\":\"demo-invite\"}");
    if (!result.ok) { println(result.errorMessage); }
}

fun main() {
    val state = AppState();
    bindAppState(state);
    val subscription = netbroSubscribe();
    if (subscription.ok) { requestSnapshot(state); }
    else { println(subscription.errorMessage); }
}

fun onNetBroUpdate(state: AppState, message: String) {
    println(message);
}

fun onNetBroResyncRequired(state: AppState) {
    requestSnapshot(state);
}
