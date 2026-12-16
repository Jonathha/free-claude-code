package com.example.fcc

import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.buildChatEditPlan
import com.example.fcc.ui.editBranchScope
import com.example.fcc.ui.chatHistoryPrefixSignature
import org.junit.Assert.*
import org.junit.Test

class ChatEditPlanTest {
    private val first = ChatUiMessage(id = "u1", role = "user", text = "primeira")
    private val answer = ChatUiMessage(id = "a1", role = "assistant", text = "resposta")
    private val second = ChatUiMessage(id = "u2", role = "user", text = "segunda", imagePath = "/image.jpg", imageMimeType = "image/jpeg")
    private val original = listOf(first, answer, second, answer.copy(id = "a2"))

    @Test fun editsExactMessageWithoutMutatingOriginal() {
        val edit = requireNotNull(buildChatEditPlan(original, "u2", " nova ", "branch-1"))
        assertEquals(listOf(first, answer), edit.prefix)
        assertEquals("u2", edit.user.id)
        assertEquals("nova", edit.user.text)
        assertEquals(second.imagePath, edit.user.imagePath)
        assertEquals(second.imageMimeType, edit.user.imageMimeType)
        assertEquals("segunda", original[2].text)
        assertEquals(4, original.size)
    }

    @Test fun rejectsInvalidRoleAndBlankTextWithoutImage() {
        assertNull(buildChatEditPlan(original, "a1", "nova", "branch"))
        assertNull(buildChatEditPlan(original, "missing", "nova", "branch"))
        assertNull(buildChatEditPlan(original, "u1", " ", "branch"))
        assertNotNull(buildChatEditPlan(original, "u2", " ", "branch"))
    }

    @Test fun editedScopeRemainsStableForFollowingTurns() {
        val edit = requireNotNull(buildChatEditPlan(original, "u2", "segunda", "branch"))
        assertEquals("branch", editBranchScope(edit.prefix, edit.user))
        assertEquals("branch", editBranchScope(edit.prefix + edit.user + answer, first))
        assertNull(editBranchScope(original, first))
        assertNotEquals(chatHistoryPrefixSignature(original), chatHistoryPrefixSignature(edit.prefix + edit.user + original.last()))
    }
}
