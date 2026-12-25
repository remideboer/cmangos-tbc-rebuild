# 6.40 General Marcus Jonathan answers a wave with words.
@{
    Account = 'tester6'; Character = 'Salute'; NeedsCommit = '676370af'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/salute'; F3 = '/wave'; F9 = '/target General Marcus Jonathan' }
    Watch = @{ said = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'General Marcus Jonathan'; full = 0; seconds = 30; clear = 'F9'; setup = 'the general is not there' } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'salute'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'wave'; cond = 'said'; text = 'by=General Marcus Jonathan'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'That he salutes back: compare the picture of "salute"'
    Judge = {
        $wave = Step 'wave'; $said = First @(Lines 'said' 'by=General Marcus Jonathan' | Where-Object { $wave -and $_.At -ge $wave.From })
        Check 'He answers the wave' $(if ($wave) { $wave.Met }) $(if ($said) { $said.F.text } else { 'not a word' })
        $early = @(Lines 'said' 'by=General Marcus Jonathan' | Where-Object { $wave -and $_.At -lt $wave.From })
        Check 'and says nothing to a salute' $(if ($wave) { !$early.Count }) "$($early.Count) lines"
    }
}
