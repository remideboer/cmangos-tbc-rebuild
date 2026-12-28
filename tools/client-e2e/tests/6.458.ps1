# 6.458 A flight master of the other faction says that he does not fly for this character, and shows no map.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester31'; Character = 'Defector'; NeedsCommit = 'e1ab3526'
    Seconds = 70
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Doras'
    Watch = @{ windows = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F11'); Every = 1500; Observe = @{ name = 'npc'; cond = 'unit'; who = 'target'; unit = 'Doras'; seconds = 20; setup = 'Doras is not there' } }
        PressOnce 'F12' 'talk' 6
    )
    NotProven = , $ClickNotTested
    Problem = { if ((Step 'talk') -and !@(Lines 'chat' 'Talk: CMSG_').Count) { "the conversation did not begin: $((Last (Lines 'chat' 'No talk')).Text)" } }
    Judge = {
        $talk = Step 'talk'
        if (!$talk) { return }
        $told = @(Lines 'chat' | Where-Object { $_.At -ge $talk.From -and $_.Text -notlike 'Talk: *' } | ForEach-Object Text)
        Check 'The chat says that Doras only flies for the Horde' ($told -contains 'Doras only flies for the Horde.') ($told -join ', ')
        Check 'No map with flight paths' (!@(Lines 'window' 'name=taxi;').Count) "$((First (Lines 'window' 'name=taxi;')).Text)"
    }
}
