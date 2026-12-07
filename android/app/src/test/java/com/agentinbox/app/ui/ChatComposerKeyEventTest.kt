package com.agentinbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatComposerKeyEventTest {

    @Test
    fun ctrlSpaceKeyDownSubmitsWhenCanSubmit() {
        val action = resolveCtrlSpaceKeyAction(
            isSpaceKey = true,
            isCtrlPressed = true,
            isAltPressed = false,
            isMetaPressed = false,
            isShiftPressed = false,
            isKeyDown = true,
            isKeyUp = false,
            repeatCount = 0,
            canSubmit = true
        )
        assertEquals(CtrlSpaceKeyAction.SUBMIT, action)
    }

    @Test
    fun ctrlSpaceKeyDownConsumesWithoutSubmittingWhenCannotSubmit() {
        val action = resolveCtrlSpaceKeyAction(
            isSpaceKey = true,
            isCtrlPressed = true,
            isAltPressed = false,
            isMetaPressed = false,
            isShiftPressed = false,
            isKeyDown = true,
            isKeyUp = false,
            repeatCount = 0,
            canSubmit = false
        )
        assertEquals(CtrlSpaceKeyAction.CONSUME_ONLY, action)
    }

    @Test
    fun ctrlSpaceKeyRepeatConsumesWithoutDuplicateSubmit() {
        val action = resolveCtrlSpaceKeyAction(
            isSpaceKey = true,
            isCtrlPressed = true,
            isAltPressed = false,
            isMetaPressed = false,
            isShiftPressed = false,
            isKeyDown = true,
            isKeyUp = false,
            repeatCount = 1,
            canSubmit = true
        )
        assertEquals(CtrlSpaceKeyAction.CONSUME_ONLY, action)
    }

    @Test
    fun ctrlSpaceKeyUpConsumesEvent() {
        val action = resolveCtrlSpaceKeyAction(
            isSpaceKey = true,
            isCtrlPressed = true,
            isAltPressed = false,
            isMetaPressed = false,
            isShiftPressed = false,
            isKeyDown = false,
            isKeyUp = true,
            repeatCount = 0,
            canSubmit = true
        )
        assertEquals(CtrlSpaceKeyAction.CONSUME_ONLY, action)
    }

    @Test
    fun plainSpacePassesThrough() {
        val action = resolveCtrlSpaceKeyAction(
            isSpaceKey = true,
            isCtrlPressed = false,
            isAltPressed = false,
            isMetaPressed = false,
            isShiftPressed = false,
            isKeyDown = true,
            isKeyUp = false,
            repeatCount = 0,
            canSubmit = true
        )
        assertEquals(CtrlSpaceKeyAction.NONE, action)
    }

    @Test
    fun extraModifierKeysPassThrough() {
        assertEquals(
            CtrlSpaceKeyAction.NONE,
            resolveCtrlSpaceKeyAction(
                isSpaceKey = true,
                isCtrlPressed = true,
                isAltPressed = true,
                isMetaPressed = false,
                isShiftPressed = false,
                isKeyDown = true,
                isKeyUp = false,
                repeatCount = 0,
                canSubmit = true
            )
        )
        assertEquals(
            CtrlSpaceKeyAction.NONE,
            resolveCtrlSpaceKeyAction(
                isSpaceKey = true,
                isCtrlPressed = true,
                isAltPressed = false,
                isMetaPressed = false,
                isShiftPressed = true,
                isKeyDown = true,
                isKeyUp = false,
                repeatCount = 0,
                canSubmit = true
            )
        )
        assertEquals(
            CtrlSpaceKeyAction.NONE,
            resolveCtrlSpaceKeyAction(
                isSpaceKey = true,
                isCtrlPressed = true,
                isAltPressed = false,
                isMetaPressed = true,
                isShiftPressed = false,
                isKeyDown = true,
                isKeyUp = false,
                repeatCount = 0,
                canSubmit = true
            )
        )
    }

    @Test
    fun nonSpaceKeyWithCtrlPassesThrough() {
        val action = resolveCtrlSpaceKeyAction(
            isSpaceKey = false,
            isCtrlPressed = true,
            isAltPressed = false,
            isMetaPressed = false,
            isShiftPressed = false,
            isKeyDown = true,
            isKeyUp = false,
            repeatCount = 0,
            canSubmit = true
        )
        assertEquals(CtrlSpaceKeyAction.NONE, action)
    }
}