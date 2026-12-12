package com.sanobld.laststats.domain

import com.sanobld.laststats.data.repository.FriendEntry
import com.sanobld.laststats.data.repository.FriendsRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class FriendsSortTest {

    private fun f(name: String, online: Boolean = false) = FriendEntry(username = name, isOnline = online)

    @Test
    fun onlineAndStarredFirst() {
        val list = listOf(f("zed"), f("amy", online = true), f("bob", online = true), f("cat"))
        val out = FriendsRepository.sort(list, setOf("bob"), emptySet())
        assertEquals(listOf("bob", "amy", "cat", "zed"), out.map { it.username })
    }

    @Test
    fun starredProfilesCountToo() {
        val list = listOf(f("amy"), f("bob"))
        val out = FriendsRepository.sort(list, emptySet(), setOf("bob"))
        assertEquals("bob", out.first().username)
    }

    @Test
    fun onlineBeatsStarred() {
        val list = listOf(f("amy"), f("bob", online = true))
        val out = FriendsRepository.sort(list, setOf("amy"), emptySet())
        assertEquals("bob", out.first().username)
    }

    @Test
    fun ties_sortByNameIgnoringCase() {
        val out = FriendsRepository.sort(listOf(f("Bob"), f("amy")), emptySet(), emptySet())
        assertEquals(listOf("amy", "Bob"), out.map { it.username })
    }
}
