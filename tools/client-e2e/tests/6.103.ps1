# 6.103 Heroic Strike of a Razormane Defender counts its weapon and its level: 38 to 50, more than an ordinary blow.
$enemy = 'Razormane Defender'
$walk = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Range 3)
@{
    Account = 'tester9'; Character = 'Struck'; NeedsCommit = '775f544b'
    Seconds = 330
    Patience = 5 # the Defender stays alive: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ log = $true; own = $true; plates = $true; enemy = $enemy }
    Steps = $walk + @(
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 20; setup = 'the Defender did not fight' } }
        @{ Keys = @('F8'); Every = 2500; Observe = @{ name = 'struck'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Heroic Strike'; by = "by=$enemy"; how = 'crit=0'; seconds = 60; setup = 'no Heroic Strike landed' } }
        @{ Keys = @('F8'); Every = 2500; Observe = @{ name = 'more'; cond = 'wait'; wait = 12; seconds = 14 } }
    )
    NotProven = 'That a Heroic Strike can be dodged, parried or blocked', 'Revenge after that'
    Problem = { OtherAttacker 'Razormane Defender' }
    Judge = {
        # What the shield took counts as well.
        $whole = { param($l) $l.F.amount + [int] $l.F.blocked + [int] $l.F.absorbed }
        $strikes = @(Lines 'log' 'SPELL_DAMAGE;spell=Heroic Strike', 'by=Razormane Defender', 'crit=0' | ForEach-Object { & $whole $_ })
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Razormane Defender', 'crit=0' | ForEach-Object { & $whole $_ })
        Check 'Heroic Strike does 38 to 50' $(if ($strikes.Count) { !@($strikes | Where-Object { $_ -lt 38 -or $_ -gt 50 }).Count }) ($strikes -join ', ')
        $mean = ($blows | Measure-Object -Average).Average; $more = ($strikes | Measure-Object -Average).Average
        Check 'More than an ordinary blow' $(if ($blows.Count -ge 3 -and $strikes.Count) { $more -ge $mean + 4 }) ('{0:0} against {1:0}' -f $more, $mean)
    }
}
