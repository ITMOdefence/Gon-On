package ru.itmo.applang.e2e

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import ru.itmo.applang.compat.Examples
import ru.itmo.applang.compiler.CompilationResult
import ru.itmo.applang.compiler.Compiler
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.concurrent.thread

@EnabledIfEnvironmentVariable(named = "GVM_BINARY", matches = ".+")
class DeathboobsGvmTest {
    @Test
    @DisplayName("Реальная GVM сохраняет сессию, читает обе порции после перезапуска и изолирует базы по app-id")
    fun `compiled examples persist detections across GVM processes`() {
        val gvm = Path.of(System.getenv("GVM_BINARY")).toAbsolutePath().normalize()
        assertTrue(Files.isExecutable(gvm), "GVM_BINARY должен указывать на исполняемый файл GVM: $gvm")
        val build = Files.createDirectories(Examples.projectRoot().resolve("build"))
        val root = Files.createTempDirectory(build, "deathboobs-gvm-")
        try {
            val writer = writeProgram(root, "write", Examples.compile("deathboobs_write"))
            val reader = writeProgram(root, "read", Examples.compile("deathboobs_read"))
            val probe = Compiler.compile("""
                fun main() {
                    val session = dbGetSession("1");
                    println(session.ok);
                    println(session.errorCode);
                    val page = dbDetectionsBetween("1700000000001", "1700000000002", "");
                    if (page.ok) { println(page.value); }
                    else { println(page.errorMessage); }
                }
            """.trimIndent())
            check(probe is CompilationResult.Success) { probe.diagnostics.joinToString("\n") }
            val query = writeProgram(root, "query", probe)
            val timestamp = "1700000000001"
            val rows = List(33) { index -> "${index + 1}\t1\t$timestamp\t\t$index\t-8\t9000\t12\t8765\t00ff" }

            assertEquals("sessionId=1\nfirstDetectionId=1\n", runGvm(gvm, root, "alpha", writer))
            assertTrue(Files.isRegularFile(root.resolve("alpha/db/main.db")))

            val history = listOf(
                "session=1\t1700000000000\t1700000000002\tFINISHED",
                "firstDetection=${rows.first()}",
                "page 1 next=$timestamp:32",
            ) + rows.take(32) + listOf("page 2 next=", rows.last())
            assertEquals(history.joinToString("\n", postfix = "\n"), runGvm(gvm, root, "alpha", reader))

            val firstPage = (listOf("true", "0", "$timestamp:32") + rows.take(32)).joinToString("\n", postfix = "\n")
            assertEquals(firstPage, runGvm(gvm, root, "alpha", query))
            assertEquals("false\n5\n\n\n", runGvm(gvm, root, "beta", query))
            assertTrue(Files.isRegularFile(root.resolve("beta/db/main.db")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `group calls persist and replay after reopening the database`() {
        val gvm = Path.of(System.getenv("GVM_BINARY")).toAbsolutePath().normalize()
        val root = Files.createTempDirectory(Examples.projectRoot().resolve("build"), "groups-")
        try {
            val source = checkNotNull(javaClass.getResource("/deathboobs_groups.al")).readText()
            val compiled = Compiler.compile(source)
            check(compiled is CompilationResult.Success) { compiled.diagnostics.joinToString("\n") }
            assertEquals(3 to 3, compiled.module.versionMajor to compiled.module.versionMinor)
            val program = Files.write(root.resolve("groups.albc"), compiled.bytes)
            repeat(2) {
                val output = runGvm(gvm, root, "groups", program)
                assertTrue("ERROR" !in output, output)
                val lines = output.lines()
                assertEquals("2\tguest\tGuest", lines[1])
                assertTrue("1\t1\t15\t17" in lines)
                assertTrue("1\t2\t2\t16\t18" in lines)
                assertEquals(2, lines.count { it == "1\t1\t8\t2" })
                assertTrue("1\t2\t7\t1\t0\t1\t1\t20\t\t-7\t8\t9000\t12\t0\t00ff" in lines)
                assertTrue("1\t1\t1\t-7\t8" in lines)
                val operations = lines.filter { it.startsWith("9\t") && it.count { ch -> ch == '\t' } == 4 }
                assertEquals(2, operations.size)
                assertEquals(operations.first(), operations.last())
                assertTrue(lines.any { it.startsWith("1\t1\t1\t9\t2\t10\t30\tNew\t") })
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `snapshot continuation restarts after another write`() {
        val gvm = Path.of(System.getenv("GVM_BINARY")).toAbsolutePath().normalize()
        val root = Files.createTempDirectory(Examples.projectRoot().resolve("build"), "snapshot-")
        try {
            val compiled = Compiler.compile("""
                fun main() {
                    val map = "1\t1\t7\t0\t0\t0\t0\t-100\t-100\t100\t100\t1000000\t0";
                    dbCreateGroup("1\towner\tOwner\tTeam\t10\t" + map);
                    val row = "\t1\t1\t7\t1\t20\t\t-7\t8\t9000\t12\t0\t";
                    var i = 1;
                    while (i <= 33) {
                        val saved = dbSaveGroupDetection(formatInt(i) + row);
                        if (!saved.ok) { println(saved.errorCode); return; }
                        i = i + 1;
                    }
                    val first = dbReadMapSnapshot("1", "");
                    val cursor = getField(first.value, "\t", 0);
                    println(cursor.value);
                    val last = dbReadMapSnapshot("1", cursor.value);
                    println(getField(last.value, "\n", 1).value);
                    dbSaveGroupDetection("34" + row);
                    val changed = dbReadMapSnapshot("1", cursor.value);
                    println(getField(changed.value, "\t", 1).value);
                }
            """.trimIndent())
            check(compiled is CompilationResult.Success) { compiled.diagnostics.joinToString("\n") }
            val program = Files.write(root.resolve("snapshot.albc"), compiled.bytes)
            assertEquals("1:34:34:32\n33\t33\t1\t-7\t8\n4\n", runGvm(gvm, root, "snapshot", program))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun writeProgram(root: Path, name: String, compiled: CompilationResult.Success): Path {
        assertEquals(3 to 2, compiled.module.versionMajor to compiled.module.versionMinor, name)
        return Files.write(root.resolve("$name.albc"), compiled.bytes)
    }

    private fun runGvm(gvm: Path, root: Path, appId: String, program: Path): String {
        val run = Files.createTempDirectory(root, "run-")
        val fifo = run.resolve("stdout")
        val log = run.resolve("process.log")
        runProcess(listOf("mkfifo", fifo.toString()), log)

        // Keep both ends open during startup so the reader and GVM can attach in either order.
        FileChannel.open(fifo, READ, WRITE).use { anchor ->
            Files.newInputStream(fifo).use { output ->
                val captured = FutureTask { output.bufferedReader(Charsets.UTF_8).readText() }
                thread(isDaemon = true, name = "gvm-test-stdout") { captured.run() }
                try {
                    runProcess(listOf(gvm.toString(), "--app-id", appId, "--data-root", root.toString(),
                        "--stdout-path", fifo.toString(), program.toString()), log)
                } finally {
                    anchor.close()
                }
                return captured.get(5, SECONDS)
            }
        }
    }

    private fun runProcess(command: List<String>, log: Path) {
        val process = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start()
        try {
            assertTrue(process.waitFor(20, SECONDS)) { "Тайм-аут: $command\n${Files.readString(log)}" }
            assertEquals(0, process.exitValue()) { "Ошибка запуска: $command\n${Files.readString(log)}" }
        } finally {
            if (process.isAlive) process.destroyForcibly().waitFor(5, SECONDS)
        }
    }
}
