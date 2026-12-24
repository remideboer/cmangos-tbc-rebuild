# 2.5 (a) Soulshatter costs one Soul Shard; (c) it halves the threat.
# Not where the character starts: there two enemies hit, and it dies while the server keeps it after the client was closed.
# A practice dummy does no harm and nothing else joins.
$enemy = 'Theramore Combat Dummy'
$threat = '1. You '
@{
    Account = 'tester'; Character = 'Lifetap'; NeedsCommit = '3e931184' # a relog does not go on with the old fight
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be the one between the dummies.' }
    Seconds = 180
    Patience = 5 # the enemy goes on fighting: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/say .threat' }
    Watch = @{ items = @{ used = 6265; made = 22103 }; log = $true; cast = $true; chat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'bags'; cond = 'bags'; item = 6265; atLeast = 1; seconds = 5; setup = 'no Soul Shard; the test characters need a fresh start' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('4'); Every = 5000; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'Shadow Bolt'; by = 'by=Lifetap'; seconds = 30; setup = 'no Shadow Bolt landed' } }
        # A bolt that was already on its way must not change the numbers in between.
        @{ Keys = @(); Observe = @{ name = 'still'; cond = 'wait'; wait = 6; seconds = 10 } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'before'; cond = 'chat'; text = $threat; seconds = 12; setup = 'no answer to .threat' } }
        @{ Keys = @('3'); Every = 2500; Observe = @{ name = 'shatter'; cond = 'cast'; spell = 'Soulshatter'; seconds = 12 } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'after'; cond = 'chat'; text = $threat; seconds = 12; setup = 'no answer to the second .threat' } }
    )
    NotProven = 'Threat with more than one attacker', 'The shard count that the button shows; the bags are counted'
    Judge = {
        $items = @(Lines 'items')
        $cast = First (Lines 'cast' 'succeeded;spell=Soulshatter')
        $had = Last @($items | Where-Object { $cast -and $_.At -lt $cast.At - 0.3 })
        $end = Last $items
        Check 'Soulshatter costs one shard' $(if ($cast) { $had.F.used - $end.F.used -eq 1 } elseif ($timeouts -contains 'shatter') { $false }) "$($had.F.used) -> $($end.F.used)"
        $read = { param($line) if ($line -and $line.Text -match '^1\. You (\d+) \((\d+)%\)') { [pscustomobject]@{ Value = [int] $Matches[1]; Percent = [int] $Matches[2] } } }
        $first = Last @(Lines 'chat' '1. You ' | Where-Object { $cast -and $_.At -le $cast.At })
        $second = First @(Lines 'chat' '1. You ' | Where-Object { $cast -and $_.At -gt $cast.At })
        # Damage is threat, one to one, also of the staff that swings by itself.
        $dealt = { param($from, $to) [int] (@(Lines 'log' 'by=Lifetap', 'to=Theramore' | Where-Object { $_.At -gt $from -and $_.At -le $to } | ForEach-Object { $_.F.amount }) | Measure-Object -Sum).Sum }
        $before = & $read (Last @(Lines 'chat' '1. You ' | Where-Object { $cast -and $_.At -le $cast.At }))
        $after = & $read (First @(Lines 'chat' '1. You ' | Where-Object { $cast -and $_.At -gt $cast.At }))
        # A bolt on an enemy at 1 health does no damage and gives no threat: nothing to halve, so no verdict.
        $want = if ($first -and $second) { ($before.Value + (& $dealt $first.At $cast.At)) / 2 + (& $dealt $cast.At $second.At) }
        # DummySpells.java soulshatter: -50 percent. Chat shows whole numbers, so one may be off.
        Check 'Soulshatter halves the threat' $(if ($before -and $after -and $before.Value -ge 100) { [math]::Abs($after.Value - $want) -le 1 }) "$($before.Value) -> $($after.Value), expected $want with the damage in between"
        Check 'The only attacker stays at 100%' $(if ($before -and $after) { $before.Percent -eq 100 -and $after.Percent -eq 100 }) "$($before.Percent)% -> $($after.Percent)%"
    }
}
