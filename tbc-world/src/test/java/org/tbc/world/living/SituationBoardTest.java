package org.tbc.world.living;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A situation is chosen from the zone the player is standing in. */
class SituationBoardTest {

    @Test
    void atWhenTwoZonesShouldKeepASeparateSituationForEach() {
        SituationBoard board = new SituationBoard();

        Situation elwynn = board.at(12);
        Situation durotar = board.at(14);

        assertEquals(12, elwynn.zoneId());
        assertEquals(14, durotar.zoneId());
        assertNotEquals(elwynn.campEventId(), durotar.campEventId());
        assertEquals(elwynn, board.at(12));
        assertNull(board.at(0));
    }

    @Test
    void enterWhenSecondPlayerArrivesShouldNotHailAgainUntilTheZoneEmpties() {
        SituationBoard board = new SituationBoard();

        Situation.Advance first = board.enter(12, 1L);
        Situation.Advance second = board.enter(12, 2L);
        board.leave(12, 1L);
        Situation.Advance stillThere = board.enter(12, 3L);
        board.leave(12, 2L);
        board.leave(12, 3L);
        Situation.Advance returned = board.enter(12, 1L);

        assertEquals(SituationState.ACTIVE, first.situation().state());
        assertEquals(Situation.ARRIVAL, ((Directive.Say) first.directives().get(0)).text());
        assertTrue(second.directives().isEmpty());
        assertTrue(stillThere.directives().isEmpty());
        assertEquals(Situation.ARRIVAL, ((Directive.Say) returned.directives().get(0)).text());
    }
}
