# 6.115 Seal of Command strikes about seven times a minute.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = 'f558780f'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 180
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; auras = $true; combat = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'seal'; cond = 'buff'; who = 'player'; spell = 'Seal of Command'; seconds = 20; setup = 'no Seal of Command' } }
        # Attack has no range that the client can tell. The next dummy, until a blow lands.
        @{ Keys = @('F7', 'F7', 'F9'); Every = 1300; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Commander'; seconds = 40; setup = 'no blow on the dummy' } }
        # The seal lasts 30 seconds.
        @{ Keys = @('F7', 'F7', 'F7', 'F7', 'F7', 'F7', '1'); Every = 1500; Observe = @{ name = 'minute'; cond = 'wait'; wait = 60; seconds = 64 } }
    )
    NotProven = 'That the damage is holy: the record has no school', 'The exact chance: by luck a minute gives 2 to 13'
    Problem = {
        $from = First (Lines 'step' 'minute')
        if ($from) {
            $swings = @(Lines 'log' 'SWING_', 'by=Commander' | Where-Object At -ge $from.At).Count
            $states = @(Lines 'buffs' | Where-Object At -gt $from.At); $off = 0
            for ($i = 0; $i -lt $states.Count; $i++) {
                $to = if ($i + 1 -lt $states.Count) { $states[$i + 1].At } else { $finished.At }
                if (($states[$i].F.names -split '/') -notcontains 'Seal of Command') { $off += $to - $states[$i].At }
            }
            if ($off -gt 5) { "the seal was off for $([int] $off) seconds" } elseif ($swings -lt 12) { "only $swings blows in the minute" }
        }
    }
    Judge = {
        $from = First (Lines 'step' 'minute')
        $done = First (Lines 'met' 'minute')
        $hits = @(Lines 'log' 'spell=Seal of Command', 'by=Commander' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' -and $from -and $_.At -ge $from.At })
        Check 'Seal of Command strikes 2 to 13 times in the minute' $(if ($hits.Count -gt 13) { $false } elseif ($done) { $hits.Count -ge 2 }) "$($hits.Count) times ($(($hits | ForEach-Object { $_.F.amount }) -join ', '))"
        $swings = @(Lines 'log' 'SWING_', 'by=Commander')
        $loose = First @($hits | Where-Object { $h = $_; !@($swings | Where-Object { $h.At - $_.At -ge -0.3 -and $h.At - $_.At -le 1.2 }).Count })
        Check 'Only with an own blow' $(if ($hits.Count) { !$loose }) $(if ($loose) { "not at $($loose.At) s" })
    }
}
