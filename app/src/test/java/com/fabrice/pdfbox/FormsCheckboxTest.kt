package com.fabrice.pdfbox

import com.fabrice.pdfbox.core.pdf.isCheckedValue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Régression : une case à cocher non touchée était décochée à l'enregistrement.
 *
 * La valeur d'un `PDCheckBox` n'est pas un booléen mais sa valeur d'export
 * (« Yes », « 1 »…). La comparaison à `"true"` seul renvoyait donc `false` pour
 * une case cochée, et `Forms.fill` appelait `unCheck()`.
 */
class FormsCheckboxTest {

    @Test
    fun `valeur saisie par l interface`() {
        assertTrue(isCheckedValue("true", "Yes"))
        assertFalse(isCheckedValue("false", "Yes"))
    }

    @Test
    fun `valeur relue dans un PDF coche`() {
        assertTrue(isCheckedValue("Yes", "Yes"))
        assertTrue(isCheckedValue("1", "1"))
    }

    @Test
    fun `etats non coches`() {
        assertFalse(isCheckedValue("Off", "Yes"))
        assertFalse(isCheckedValue("", "Yes"))
        assertFalse(isCheckedValue("Yes", null))
        assertFalse(isCheckedValue("No", "Yes"))
    }
}
