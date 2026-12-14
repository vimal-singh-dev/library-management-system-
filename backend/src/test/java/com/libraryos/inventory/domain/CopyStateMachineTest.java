package com.libraryos.inventory.domain;

import com.libraryos.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CopyStateMachineTest {

    private final CopyStateMachine machine = new CopyStateMachine();

    @Test
    void blocksDamagedBookDirectlyBecomingAvailable() {
        assertThatThrownBy(() -> machine.validateTransition("DAMAGED", "AVAILABLE"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void blocksAnyTransitionOutOfWithdrawn() {
        assertThatThrownBy(() -> machine.validateTransition("WITHDRAWN", "AVAILABLE"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void allowsDamagedThroughRepairToAvailable() {
        assertThatCode(() -> machine.validateTransition("DAMAGED", "UNDER_REPAIR")).doesNotThrowAnyException();
        assertThatCode(() -> machine.validateTransition("UNDER_REPAIR", "AVAILABLE")).doesNotThrowAnyException();
    }

    @Test
    void allowsLostBookRecovery() {
        assertThatCode(() -> machine.validateTransition("LOST", "AVAILABLE")).doesNotThrowAnyException();
    }
}
