fun show(r: TextResult) {
    if (r.ok) { println(r.value); }
    else { println("ERROR " + formatInt(r.errorCode)); }
}
fun main() {
    val map = "1\t1\t7\t0\t0\t0\t0\t-100\t-100\t100\t100\t1000000\t0";
    val verifier = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    show(dbCreateGroup("1\towner\tOwner\tTeam\t10\t" + map));
    show(dbRegisterParticipant("guest", "Guest"));
    show(dbFindParticipant("owner"));
    show(dbGetParticipant("2"));
    show(dbListParticipants(""));
    show(dbGetGroup("1"));
    show(dbGetMapSettings("1"));
    show(dbListGroups(""));
    show(dbReadMapSnapshot("1", ""));
    show(dbUpdateGroup("2\t1\t1\t1\tNew"));
    show(dbCreateInvitation("3\t1\t1\t" + verifier + "\t15"));
    show(dbFindInvitation(verifier));
    show(dbJoinGroupByInvitation("4\t1\t2\t" + verifier + "\t16"));
    show(dbGetGroupMembership("1", "2"));
    show(dbListGroupMembers("1", ""));
    show(dbRevokeInvitation("5\t1\t1\t1\t17"));
    show(dbGetInvitation("1"));
    show(dbLeaveGroup("6\t1\t2\t18"));
    show(dbAddGroupMember("7\t1\t1\t2\t19"));
    val record = "8\t1\t2\t7\t1\t20\t\t-7\t8\t9000\t12\t\t00ff";
    show(dbSaveGroupDetection(record));
    show(dbSaveGroupDetection(record));
    show(dbGetGroupDetection("1"));
    show(dbGetMapPoint("1"));
    show(dbListGroupPoints("1", ""));
    show(dbReadMapSnapshot("1", ""));
    val operation = dbGetOperationResult("2", "1", "8");
    show(operation);
    if (operation.ok) { show(dbReplayOperation("2\t1\t8\t9\t" + getField(operation.value, "\t", 1).value)); }
    show(dbCloseGroup("9\t1\t1\t30"));
}
