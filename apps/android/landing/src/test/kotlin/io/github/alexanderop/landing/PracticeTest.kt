package io.github.alexanderop.landing

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import java.time.LocalDate
import kotlinx.serialization.json.Json

class PracticeTest {
    private fun tone(a: Int,b: Int): ShortArray {
        var phase = 0.0
        return ShortArray(RATE/2) { i ->
            phase += 2*PI*(a+(b-a)*i/(RATE*.5))/RATE
            (sin(phase)*9500).toInt().toShort()
        }
    }

    @Test fun fallingAndRisingAreRelativeToTheSpeaker() {
        for (f in listOf(110,170,260)) {
            for ((delta,name) in listOf(40 to "Rising",-30 to "Falling",0 to "Level")) {
                val take = tone(f,f+delta)+ShortArray(8000)+tone(f,f)+ShortArray(24000)
                val r = analyze(take)
                assertEquals(name,r.trend)
                assertEquals(500,r.gap)
                assertEquals(500,r.boundary)
            }
        }
    }
    @Test fun endSilenceIsNeverThePause() {
        val take = ShortArray(4000)+tone(190,130)+ShortArray(RATE*3)
        val r = analyze(take)
        assertNull(r.gap)
        assertNull(r.trend)
    }
    @Test fun silenceNoiseClippingAndEmptyTakesHaveNoScore() {
        val random = kotlin.random.Random(1)
        for(pcm in listOf(ShortArray(0),ShortArray(RATE),ShortArray(RATE){ random.nextInt(-500,500).toShort() },
            ShortArray(RATE){Short.MAX_VALUE})) {
            val r = analyze(pcm)
            assertNotNull(r.warning)
            assertNull(r.gap)
            assertNull(r.trend)
            assertNull(r.wpm)
        }
    }
    @Test fun recognizedEndingSelectsShorterGapAndIgnoresTrailingSilenceForPace() {
        val take = tone(230,150)+ShortArray(3200)+tone(200,190)+ShortArray(9600)+tone(150,160)+ShortArray(RATE)
        val t = Transcript("Um, try this again.",listOf(Word("try",200)))
        val r = analyze(take,t,"Um, try.")
        assertEquals(200,r.gap)
        assertEquals(104,r.wpm)
        assertEquals(listOf("Um"),t.fillers)
        assertEquals("Try this again.",shorten(t.text))
    }
    @Test fun recallScheduleSurvivesPersistenceAndUndo() {
        val id = lessons.last().id
        val day = LocalDate.of(2026,12,25)
        var j = update(Journal(),Change.Star(id))
        repeat(2) { i ->
            j=update(j,Change.Start(Practice(id,Level.Recall)))
            val finish=Change.Finish(SetLog(id,day.plusDays(i.toLong()).toString(),Level.Recall))
            j=update(j,finish)
            assertEquals(j,update(j,finish))
        }
        val restored=Json.decodeFromString<Journal>(Json.encodeToString(j))
        assertTrue(restored.due(day.plusDays(3)).isEmpty())
        assertEquals(id,restored.due(day.plusDays(4)).single().id)
        assertEquals(id,update(restored,Change.Undo).due(day.plusDays(1)).single().id)
    }
    @Test fun dailyPlansAreCompleteAndUnique() {
        assertEquals(lessons.size,lessons.distinctBy { it.id }.size)
        assertTrue(lessons.all { it.first.isNotBlank() && it.second.isNotBlank() })
        val j = Journal(stars=lessons.map { it.id }.toSet())
        repeat(365) { day ->
            val ids=j.daily(LocalDate.ofEpochDay(day.toLong()))
            assertEquals(3,ids.distinct().size)
            assertTrue(ids.all { j.find(it)!=null })
        }
    }
    @Test fun draftsDoNotSilentlyLoseWords() {
        assertEquals("First" to "Second",splitScript(" First\nSecond "))
        assertEquals("Two words" to "",splitScript("Two words"))
        assertEquals("Hello!" to "Goodbye.",splitScript("Hello! Goodbye."))
    }
    @Test fun contrastingSpokenExamples() {
        for ((i,direction) in listOf("Rising","Falling").withIndex()) {
            val bytes = requireNotNull(javaClass.getResource("/$i.pcm")).readBytes()
            val pcm = ShortArray(bytes.size/2)
            java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
            val r = analyze(pcm)
            assertEquals(direction,r.trend)
            assertTrue((r.gap ?: 0) in 600..850)
        }
    }
    @Test fun dailyQueueCanResumeBetweenSets() {
        val ids = Journal().daily(LocalDate.of(2026,1,1))
        var j=Journal(active=Practice(ids.first(),routine=ids.drop(1)))
        for (id in ids) {
            assertEquals(id,j.active?.id)
            j=update(j,Change.Finish(SetLog(id)))
            j=Json.decodeFromString<Journal>(Json.encodeToString(j))
        }
        assertNull(j.active)
        assertEquals(3,j.log.size)
    }
}
