# 4.4 .threat names everybody on the list of the enemy with a share. 4.5: the same list with the companion selected.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = '676370af'
    Seconds = 140
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion Heroics'; F3 = '/say .threat'; F4 = '/target Heroics'; F7 = "/startattack`n/petattack"; F9 = '/targetenemy' }
    Watch = @{ chat = $true; log = $true; ally = 'Heroics' }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in front' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_DAMAGE'; by = 'by=Commander'; seconds = 20; setup = 'no hit on the dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'ally'; cond = 'ally'; kind = '_DAMAGE'; by = 'by=Heroics'; seconds = 25; setup = 'the companion did not fight along' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'list'; cond = 'chat'; text = 'Threat on'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'read'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'companion'; cond = 'unit'; who = 'target'; unit = 'Heroics'; seconds = 10; setup = 'companion could not be selected' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'list again'; cond = 'chat'; text = 'Threat on'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'The size of the threat (6.36, 6.37)', 'An enemy that changes its target'
    Judge = {
        foreach ($look in @('list', 'read', '4.4'), @('list again', 'end', '4.5')) {
            $from = Step $look[0]; $to = Step $look[1]
            if (!$from) { continue }
            Check "$($look[2]) The list comes" $from.Met $(if ($from.Met) { 'yes' } else { 'no' })
            if (!$from.Met -or !$to) { continue }
            $told = @(Lines 'chat' | Where-Object { $_.At -ge $from.From -and $_.At -le $to.To })
            $head = First @($told | Where-Object { $_.Text -like '*Threat on*' })
            Check "$($look[2]) It is about the dummy" $head.Text.Contains('Theramore Combat Dummy') $head.Text
            # One message with several lines, or a message for each.
            $rows = @(($told | ForEach-Object Text) -join "`n" -split '\\n|\n' | Where-Object { $_ -match '^\s*\d+\. .+ \d+ \(\d+%\)' })
            Check "$($look[2]) You and the companion are on it" ([bool] (@($rows -match '^\s*\d+\. You ').Count -eq 1 -and @($rows -match '^\s*\d+\. Heroics ').Count -eq 1)) ($rows -join ' | ')
            Check "$($look[2]) The first has 100%" ([bool] ("$(First $rows)" -match '\(100%\)')) "$(First $rows)"
            Check "$($look[2]) One has the aggro" (@($rows -match 'has aggro').Count -eq 1) "$(@($rows -match 'has aggro').Count)"
        }
    }
}
