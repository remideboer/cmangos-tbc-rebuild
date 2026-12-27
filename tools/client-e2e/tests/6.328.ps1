# 6.328 Mangle gives a combo point and makes Shred a third stronger.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester19'; Character = 'Shredder'; NeedsCommit = '8900e962'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F3 = '/cast Cat Form'; F9 = '/targetenemy'; F6 = '/cast Shred'; F7 = '/cast Mangle (Cat)()' }
    Watch = @{ log = $true; cast = $true; combo = $true; marks = $true; rage = $true; powerType = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'cat'; cond = 'power'; kind = 3; seconds = 20; setup = 'no Cat Form' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        # First, while there are no combo points yet.
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'mangle'; cond = 'debuff'; who = 'target'; spell = 'Mangle (Cat)'; seconds = 25 } }
        # Mangle lasts twelve seconds.
        @{ Keys = @('F6', 'F6', 'F6', 'F6', 'F7'); Every = 1500; Observe = @{ name = 'stronger'; cond = 'wait'; wait = 75; seconds = 77 } }
        # Energy for one Shred every six seconds.
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'plain'; cond = 'wait'; wait = 50; seconds = 52 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That bleeding wounds grow too', 'Mangle of a bear'
    Problem = { if (Lines 'error' 'You must be behind your target') { 'the druid does not stand behind the dummy' } }
    Judge = {
        $mangle = First (Lines 'log' 'SPELL_DAMAGE;spell=Mangle', 'by=Shredder')
        if ($mangle) {
            $had = (Held 'combo' ($mangle.At - 0.1)).F.count
            $got = @(Lines 'combo' | Where-Object { $_.At -ge $mangle.At - 0.1 -and $_.At -le $mangle.At + 1 })
            # With five points one more does not show.
            Check 'Mangle gives a combo point' $(if ($null -ne $had -and $had -lt 5) { [bool] @($got | Where-Object { $_.F.count -gt $had }).Count }) "$had to $(($got | ForEach-Object { $_.F.count }) -join ', ')"
        }
        $by = @{ $true = @(); $false = @() }
        foreach ($shred in @(Lines 'log' 'SPELL_DAMAGE;spell=Shred', 'by=Shredder')) {
            # The mark came or went in the same moment: left out.
            $before = "$((Held 'marks' ($shred.At - 0.4)).F.names)" -match 'Mangle'
            $after = "$((Held 'marks' ($shred.At + 0.2)).F.names)" -match 'Mangle'
            if ($before -eq $after) { $by[$before] += $shred.F }
        }
        # Three of four blows on these dummies are critical, so a critical Shred is compared with critical ones.
        $ratios = @(foreach ($crit in 0, 1) {
            $plain = @($by[$false] | Where-Object { $_.crit -eq $crit } | ForEach-Object { $_.amount })
            if ($plain.Count -ge 3) { $by[$true] | Where-Object { $_.crit -eq $crit } | ForEach-Object { $_.amount / ($plain | Measure-Object -Average).Average } }
        })
        $ratio = if ($ratios.Count -ge 3) { ($ratios | Measure-Object -Average).Average }
        Check 'A Shred on it does 30 percent more' $(if ($ratio) { $ratio -ge 1.2 -and $ratio -le 1.4 }) "$(if ($ratio) { '{0:0.00}' -f $ratio }) $(@($by[$false] | ForEach-Object { $_.amount }) -join ' ') against $(@($by[$true] | ForEach-Object { $_.amount }) -join ' ')"
    }
}
