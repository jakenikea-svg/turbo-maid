package dev.turbomaid.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeftoverMatcherTest {

    private val matcher = LeftoverMatcher()

    @Test
    fun `package-like name of uninstalled app is a leftover`() {
        assertTrue(matcher.isLeftover("com.example.oldgame", emptySet()))
        assertTrue(matcher.isLeftover("com.example.oldgame", setOf("com.other.app")))
    }

    @Test
    fun `exact installed package is protected`() {
        assertFalse(matcher.isLeftover("com.keeper", setOf("com.keeper")))
    }

    @Test
    fun `installed package protects its dotted children`() {
        assertFalse(matcher.isLeftover("com.keeper.x", setOf("com.keeper")))
    }

    @Test
    fun `letters past a dot boundary are not prefix protection`() {
        assertTrue(matcher.isLeftover("com.keeperx.x", setOf("com.keeper")))
    }

    @Test
    fun `uppercase names are rejected`() {
        assertFalse(matcher.isLeftover("Com.example.app", emptySet()))
        assertFalse(matcher.isLeftover("com.Example.app", emptySet()))
    }

    @Test
    fun `single segment names are rejected`() {
        assertFalse(matcher.isLeftover("downloads", emptySet()))
        assertFalse(matcher.isLeftover("", emptySet()))
    }

    @Test
    fun `segments starting with a digit are rejected`() {
        assertFalse(matcher.isLeftover("9com.example", emptySet()))
        assertFalse(matcher.isLeftover("com.9example", emptySet()))
    }

    @Test
    fun `deeper installed packages protect their own prefixes`() {
        assertFalse(matcher.isLeftover("com.example.app.old", setOf("com.example.app")))
        assertTrue(matcher.isLeftover("com.example.app.old", setOf("com.example.b")))
    }
}
