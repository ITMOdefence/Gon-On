fun main() {
    val session = dbStartSession("1700000000000");
    if (!session.ok) {
        println(session.errorMessage);
        return;
    }

    var firstDetectionId = "";
    var index = 0;
    while (index < 33) {
        val record = session.value + "\t1700000000001\t\t" + formatInt(index)
            + "\t-8\t9000\t12\t8765\t00ff";
        val detection = dbSaveDetection(record);
        if (!detection.ok) {
            println(detection.errorMessage);
            return;
        }
        if (index == 0) { firstDetectionId = detection.value; }
        index = index + 1;
    }

    val finished = dbFinishSession(session.value, "1700000000002");
    if (!finished.ok) {
        println(finished.errorMessage);
        return;
    }

    val saved = writeText("deathboobs-example.txt", session.value + "\t" + firstDetectionId);
    if (!saved.ok) {
        println(saved.errorMessage);
        return;
    }
    println("sessionId=" + session.value);
    println("firstDetectionId=" + firstDetectionId);
}
