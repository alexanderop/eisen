package io.github.alexanderop.eisen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The scripts between a push and the phones, run as they are with a fake `gh`: `bin/release-status` says where a commit
 * is from what GitHub answers (the fake's files), and `bin/check-handles` refuses a base it cannot see, which in CI's
 * shallow clone once compared nothing with nothing and passed.
 */
class ReleaseScriptsTest {
    @get:Rule val temp = TemporaryFolder()

    private val root = File("../../..").canonicalFile
    private lateinit var answers: File
    private lateinit var bin: File

    private val commit = "a".repeat(40)
    private val later = "b".repeat(40)
    private val earlier = "c".repeat(40)
    private val digest = "7a71fcba2d91cd6a905dbb4238ad2e3bd224b66825f2db1a9115367d18cb7b68"

    @Before fun fake() {
        answers = temp.newFolder("answers")
        bin = temp.newFolder("bin")
        // What gh prints for each call is a file of answers/; a call without one is GitHub's 404.
        File(bin, "gh").apply {
            writeText(
                """
                #!/bin/bash
                echo "$*" >> "${'$'}FAKE_GH/calls"
                [ -e "${'$'}FAKE_GH/offline" ] && { echo "error connecting to api.github.com" >&2; exit 1; }
                case "${'$'}1 ${'$'}2" in
                  "release view") answer=release ;;
                  "run list") answer=runs ;;
                  "run view") answer="jobs-${'$'}3" ;;
                  "api "*) answer="compare-${'$'}{2##*/compare/}" ;;
                  *) answer=none ;;
                esac
                [ -f "${'$'}FAKE_GH/${'$'}answer" ] && exec cat "${'$'}FAKE_GH/${'$'}answer"
                if [ "${'$'}1" = release ]; then echo "release not found" >&2; else echo "gh: Not Found (HTTP 404)" >&2; fi
                exit 1
                """.trimIndent() + "\n",
            )
            setExecutable(true)
        }
    }

    private fun answer(name: String, text: String) = File(answers, name).writeText(text)

    /** `newer` is [older] or later in its history, as GitHub's compare says. */
    private fun includes(newer: String, older: String, state: String = "ahead") = answer("compare-$older...$newer", state)

    private fun release(notes: String, apkDigest: String? = digest) = answer(
        "release",
        """{"name": "Eisen for Android (build 82)", "url": "https://github.com/o/r/releases/tag/android-latest", "body": ${quote(notes)},
            "assets": [{"name": "eisen.apk", "updatedAt": "2026-12-19T17:10:46Z"${apkDigest?.let { ", \"digest\": \"sha256:$it\"" } ?: ""}}]}""",
    )

    private fun notes(from: String) =
        "Eisen for Android, build 82 from ${from.take(7)}. Download eisen.apk on your phone. SHA-256: $digest. Commit: $from"

    private fun workflowRun(number: Int, head: String, status: String, conclusion: String = "") =
        """{"databaseId": ${number + 1000}, "number": $number, "headSha": "$head", "status": "$status", "conclusion": "$conclusion", "url": "https://github.com/o/r/actions/runs/$number"}"""

    private fun quote(text: String) = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun status(vararg args: String): Pair<Int, String> = script("bin/release-status", *args)

    private fun script(path: String, vararg args: String): Pair<Int, String> {
        val builder = ProcessBuilder(File(root, path).path, *args).directory(root).redirectErrorStream(true)
        builder.environment()["PATH"] = "${bin.path}:${System.getenv("PATH")}"
        builder.environment()["FAKE_GH"] = answers.path
        val process = builder.start()
        val output = process.inputStream.bufferedReader().readText()
        assertTrue("$path did not end", process.waitFor(60, TimeUnit.SECONDS))
        return process.exitValue() to output
    }

    @Test fun `published when android-latest was built from the commit or a later one`() {
        release(notes(later))
        includes(later, commit)
        val (code, output) = status(commit)
        assertEquals(output, 0, code)
        assertTrue(output, output.startsWith("published: aaaaaaa is in build 82 (from bbbbbbb), uploaded 2026-12-19T17:10:46Z"))
        assertTrue(output, digest in output)
    }

    @Test fun `the notes of the releases before the full commit name its first seven characters`() {
        release("Eisen for Android, build 82 from ${commit.take(7)}. SHA-256: $digest")
        includes(commit.take(7), commit, "identical")
        assertEquals(0, status(commit).first)
    }

    @Test fun `a release whose APK is not the one its notes verified is a failure, not published`() {
        release(notes(commit), apkDigest = "0".repeat(64))
        includes(commit, commit, "identical")
        val (code, output) = status(commit)
        assertEquals(output, 1, code)
        assertTrue(output, output.startsWith("failure: android-latest does not hold together"))
    }

    @Test fun `release notes alone cannot prove which APK is published`() {
        release(notes(commit), apkDigest = null)
        includes(commit, commit, "identical")
        val (code, output) = status(commit)
        assertEquals(output, 5, code)
        assertTrue(output, output.startsWith("unknown:"))
    }

    @Test fun `not pushed when GitHub's main does not have it`() {
        release(notes(earlier))
        val (code, output) = status(commit)
        assertEquals(output, 4, code)
        assertTrue(output, output.startsWith("not pushed:"))
    }

    @Test fun `pending while a run that includes it is queued or running, the oldest named first`() {
        release(notes(earlier))
        includes("main", commit)
        answer("runs", "[${workflowRun(85, later, "queued")}, ${workflowRun(84, commit, "in_progress")}, ${workflowRun(83, earlier, "completed", "success")}]")
        includes(later, commit)
        includes(commit, commit, "identical")
        includes(earlier, commit, "behind")
        val (code, output) = status(commit)
        assertEquals(output, 2, code)
        assertTrue(output, output.startsWith("pending: run #84 (in progress) from aaaaaaa includes aaaaaaa, and 1 after it"))
        assertTrue(File(answers, "calls").readText().contains("run list --workflow android.yml --branch main"))
    }

    @Test fun `failure names the jobs of the newest run that includes it`() {
        release(notes(earlier))
        includes("main", commit)
        answer("runs", "[${workflowRun(84, later, "completed", "failure")}, ${workflowRun(83, commit, "completed", "cancelled")}, ${workflowRun(82, earlier, "completed", "success")}]")
        includes(later, commit)
        includes(commit, commit, "identical")
        answer("jobs-1084", """{"jobs": [{"name": "Test and build", "conclusion": "success"}, {"name": "Exercise the signed APK", "conclusion": "failure"}, {"name": "Publish release", "conclusion": "skipped"}]}""")
        val (code, output) = status(commit)
        assertEquals(output, 1, code)
        assertTrue(output, output.startsWith("failure: run #84 from bbbbbbb ended failure in Exercise the signed APK"))
        assertTrue(output, "https://github.com/o/r/actions/runs/84" in output)
    }

    @Test fun `pushed when main has it but no run includes it yet`() {
        release(notes(earlier))
        includes("main", commit)
        answer("runs", "[${workflowRun(82, earlier, "completed", "success")}]")
        val (code, output) = status(commit)
        assertEquals(output, 3, code)
        assertTrue(output, output.startsWith("pushed:"))
    }

    @Test fun `unknown, not a guess, when GitHub cannot be asked`() {
        answer("offline", "")
        val (code, output) = status(commit)
        assertEquals(output, 5, code)
        assertTrue(output, output.startsWith("unknown: gh release view: error connecting"))
    }

    @Test fun `check-handles refuses a base it does not have instead of passing on an empty diff`() {
        val (code, output) = script("bin/check-handles", "0".repeat(40))
        assertEquals(output, 1, code)
        assertTrue(output, output.contains("no commit"))
    }
}
