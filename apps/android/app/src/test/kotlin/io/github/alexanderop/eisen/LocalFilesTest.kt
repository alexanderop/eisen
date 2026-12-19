package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.runtime.Backups
import io.github.alexanderop.eisen.app.runtime.LocalFiles
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.feature.food.quickPlateItem
import io.github.alexanderop.eisen.feature.timer.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalFilesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun recoverEveryInterruptionOfLoggingAPlateOrFinishingATimer() {
        val plate = listOf(quickPlateItem(230, 15, "Toast", "slice"))
        val run = TimerRun("test", "Quick", TimerConfig(TimerMode.TABATA, 10, 5, 2), DEFAULT_TIMER_CALLS, 1000)
        val before = freshState()
        for (timer in listOf(false, true)) for (stage in 0..3) {
            val dir = folder.newFolder()
            val old = LocalFiles(dir)
            val side = if (timer) "timer-run.json" else "plate.json"
            val after = if (timer) before.copy(timerSessions = listOf(requireNotNull(timerSession(run, 41000, true))))
                else before.copy(foodLog = listOf(plate.single().entry.copy(day = "2026-11-25", at = NOW)))
            old.write(listOf(Cmd.Save(before), if (timer) Cmd.SaveTimer(run) else Cmd.SavePlate(plate)))
            dir.resolve("eisen.json.tmp").writeText(encodeState(after))
            if (stage >= 1) dir.resolve("pending-commit").writeText("+eisen.json\n-$side")
            if (stage >= 2) check(dir.resolve("eisen.json.tmp").renameTo(dir.resolve("eisen.json")))
            if (stage >= 3) check(dir.resolve(side).delete())

            val opened = LocalFiles(dir)
            repeat(2) { opened.recover() }
            assertEquals(if (stage == 0) before else after, opened.state())
            assertEquals(timer && stage == 0, opened.timer() != null)
            assertEquals(!timer && stage == 0, opened.plate().isNotEmpty())
        }
    }

    @Test fun unreadableStateIsNeverTreatedAsFirstLaunch() {
        val files = LocalFiles(folder.root)
        assertNull(files.state())
        val file = folder.newFile("eisen.json").apply { writeText("{") }
        assertThrows(IllegalStateException::class.java) { files.state() }
        assertEquals("{", file.readText())
    }

    @Test fun threeYearsOfDiaryEntriesSurviveTheDiskAndBackupReaders() {
        val diary = freshState().copy(foodLog = List(3 * 365 * 6) { index ->
            val at = NOW - index * 14_400_000L
            val day = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneOffset.UTC).toLocalDate()
            io.github.alexanderop.eisen.feature.food.quickEntry(420, 20, "Oats and fruit", "entry-$index", at, day.toString())
        })
        val files = LocalFiles(folder.root)
        files.write(listOf(Cmd.Save(diary)))
        val bytes = Backups.encode(diary)
        assertEquals(diary, files.state())
        assertEquals(Loaded.Ok(diary), Backups.decode(bytes.inputStream()))
    }

    @Test fun boundedBackupReaderStopsAtTheFirstExcessByte() {
        val bytes = Backups.encode(freshState())
        assertTrue(Backups.decode(bytes.inputStream(), bytes.size) is Loaded.Ok)
        val stream = (bytes + ByteArray(100)).inputStream()
        assertTrue(Backups.decode(stream, bytes.size) is Loaded.Broken)
        assertEquals(99, stream.available())
    }

    private companion object {
        const val NOW = 1795593600000L
    }
}
