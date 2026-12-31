package org.tbc.content;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.luava.runtime.LuaState;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-1343: the quest log and the tracker show what the group has, where the client counts only the own bags. */
class CompanionPartyBarQuestTest {
    private final LuaState lua = new LuaState();

    @BeforeEach
    void loadWithTwoQuests() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/addons/fake-client.lua")) {
            lua.eval(new String(in.readAllBytes(), StandardCharsets.UTF_8), "@fake-client.lua");
        }
        lua.eval("""
                drawn = 0
                function QuestWatch_Update() drawn = drawn + 1 end
                function GetQuestLogSelection() return 2 end
                function GetQuestLink(i)
                    if i > 1 then return "|cffffff00|Hquest:" .. i .. "00:5|h[Quest]|h|r" end
                end
                function GetQuestLogTitle(i)
                    if i == 1 then return "Elwynn", 0, nil, nil, 1, nil, nil, nil end
                    return "Quest " .. i, 5, "Elite", 0, nil, nil, nil, 1
                end
                function GetQuestLogLeaderBoard(j, i)
                    if j == 1 then return "Wolf slain: 2/5", "monster", nil end
                    return "Herb: of the Moon: 5/8", "item", nil
                end
                function show(...)
                    local out = {}
                    for i = 1, select("#", ...) do out[i] = tostring((select(i, ...))) end
                    return table.concat(out, ",")
                end
                """);
        Path addon = Path.of(System.getProperty("user.dir"))
                .resolve("../content/addons/CompanionPartyBar/CompanionPartyBar.lua").normalize();
        lua.eval(Files.readString(addon), "@CompanionPartyBar.lua");
    }

    @AfterEach
    void close() {
        lua.close();
    }

    private void assertShows(String expected, String call) {
        assertEquals(expected, lua.eval("return show(" + call + ")").toLuaString());
    }

    @Test
    void withoutCompanionsTheClientDecides() {
        assertShows("Herb: of the Moon: 5/8,item,nil", "GetQuestLogLeaderBoard(2)");
        assertShows("Quest 2,5,Elite,0,nil,nil,nil,1", "GetQuestLogTitle(2)");
        assertShows("Elwynn,0,nil,nil,1,nil,nil,nil", "GetQuestLogTitle(1)");
    }

    @Test
    void theTotalOfTheGroupFinishesTheObjectiveAndTheQuest() {
        lua.eval("receive('GroupQuest;200;1;8;Herb: of the Moon')");
        assertShows("Herb: of the Moon: 8/8,item,1", "GetQuestLogLeaderBoard(2)");
        assertShows("Herb: of the Moon: 8/8,item,1", "GetQuestLogLeaderBoard(2, 2)");
        assertShows("Wolf slain: 2/5,monster,nil", "GetQuestLogLeaderBoard(1, 2)");
        assertShows("Quest 2,5,Elite,0,nil,nil,1,1", "GetQuestLogTitle(2)");
        assertShows("Herb: of the Moon: 5/8,item,nil", "GetQuestLogLeaderBoard(2, 3)");
        assertShows("Elwynn,0,nil,nil,1,nil,nil,nil", "GetQuestLogTitle(1)");
        assertShows("1", "drawn");
    }

    @Test
    void afterTheLastCompanionLeftTheClientDecidesAgain() {
        lua.eval("receive('GroupQuest;200;0;7;Herb: of the Moon')");
        assertShows("Herb: of the Moon: 7/8,item,nil", "GetQuestLogLeaderBoard(2)");
        lua.eval("receive('GroupQuest;200;')");
        assertShows("Herb: of the Moon: 5/8,item,nil", "GetQuestLogLeaderBoard(2)");
    }
}
