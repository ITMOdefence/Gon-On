fun printRows(page: String) {
    var index = 1;
    var row = getField(page, "\n", index);
    while (row.ok && row.value != "") {
        println(row.value);
        index = index + 1;
        row = getField(page, "\n", index);
    }
}

fun printHistory(sessionId: String) {
    var cursor = "";
    var pageNumber = 1;
    var hasMore = true;
    while (hasMore) {
        val page = dbSessionHistory(sessionId, cursor);
        if (!page.ok) {
            println(page.errorMessage);
            return;
        }
        val next = getField(page.value, "\n", 0);
        if (!next.ok) {
            println(next.errorMessage);
            return;
        }
        println("page " + formatInt(pageNumber) + " next=" + next.value);
        printRows(page.value);
        cursor = next.value;
        hasMore = cursor != "";
        pageNumber = pageNumber + 1;
    }
}

fun main() {
    val saved = readText("deathboobs-example.txt");
    if (!saved.ok) {
        println(saved.errorMessage);
        return;
    }
    val sessionId = getField(saved.value, "\t", 0);
    val detectionId = getField(saved.value, "\t", 1);
    if (!sessionId.ok || !detectionId.ok) {
        println("Invalid example IDs");
        return;
    }

    val session = dbGetSession(sessionId.value);
    if (!session.ok) {
        println(session.errorMessage);
        return;
    }
    println("session=" + session.value);

    val detection = dbGetDetection(detectionId.value);
    if (!detection.ok) {
        println(detection.errorMessage);
        return;
    }
    println("firstDetection=" + detection.value);
    printHistory(sessionId.value);
}
