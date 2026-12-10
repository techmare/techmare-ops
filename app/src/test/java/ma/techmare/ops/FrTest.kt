package ma.techmare.ops

import ma.techmare.ops.data.Fr
import ma.techmare.ops.work.Checks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrTest {
    @Test fun dirhams() {
        assertEquals("12 900 DH", Fr.dh(12900).replace(' ', ' ').replace(' ', ' '))
        assertEquals("—", Fr.dh(null))
    }
    @Test fun moroccanPhonesForWhatsApp() {
        assertEquals("212612345678", Fr.intl("06 12 34 56 78"))
        assertEquals("212612345678", Fr.intl("+212 6 12 34 56 78"))
        assertEquals("212612345678", Fr.intl("00212612345678"))
    }
    @Test fun serverErrorsInFrench() {
        assertEquals("Une commande ne peut pas passer de « Livrée » à « Nouvelle ».", Fr.error("An order can't go from « livrée » to « nouvelle »."))
        assertTrue(Fr.error("Not yet: No grade · 1 of 3 photos of the unit itself.").startsWith("Pas encore publiable : pas de grade · 1 photo(s) de l’unité sur 3"))
        assertEquals("Commande TM-123 introuvable.", Fr.error("Order TM-123 not found"))
        assertEquals("Something new", Fr.error("Something new"))
    }
    @Test fun everyStatusMoveIsLabelled() {
        Fr.MOVES.forEach { (from, moves) ->
            assertTrue(from in Fr.ST)
            moves.forEach { (to, label) -> assertTrue("$from → $to", to in Fr.ST && label.isNotBlank()) }
        }
        Fr.NEXT.forEach { (from, next) -> assertTrue(Fr.MOVES.getValue(from).first().first == next.first) }
    }
    @Test fun firstCheckOnlySetsTheBaseline() {
        assertEquals(emptyList<Int>(), Checks.newSince(-1, listOf(3, 4)))
        assertEquals(listOf(5, 7), Checks.newSince(4, listOf(7, 2, 5, 4)))
    }
    @Test fun serverTimesAreUtc() {
        assertEquals("—", Fr.whenStr("garbage"))
        assertTrue(Fr.dateLabel("2026-12-10") == "10 déc. 2026")
    }
}
