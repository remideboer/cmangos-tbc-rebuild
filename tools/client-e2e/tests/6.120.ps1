# 6.120 Cold Blood: the next Eviscerate is critical and takes it away.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Coldblood'; NeedsCommit = 'f558780f'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 140
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; auras = $true; combo = $true; cast = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 1200; Observe = @{ name = 'points'; cond = 'combo'; count = 5; seconds = 50; setup = 'no five combo points' } }
        @{ Keys = @('3'); Every = 1200; Observe = @{ name = 'cold'; cond = 'buff'; who = 'player'; spell = 'Cold Blood'; seconds = 12; setup = 'no Cold Blood' } }
        @{ Keys = @('2'); Every = 1200; Observe = @{ name = 'eviscerate'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Eviscerate'; by = 'by=Coldblood'; seconds = 20; setup = 'no Eviscerate' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 3 } }
    )
    NotProven = 'That it is no luck: an Eviscerate can be critical without Cold Blood too'
    Judge = {
        $cold = Carried 'buffs' 'Cold Blood'
        $hit = First @(Lines 'log' 'spell=Eviscerate', 'by=Coldblood' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        if (!$cold -or !$hit) { return }
        Check 'Eviscerate is critical' $(if ($hit.Text -like 'SPELL_DAMAGE*') { $hit.F.crit -eq 1 }) $hit.Text
        Check 'Cold Blood is gone with it' $(if ($cold.To) { [math]::Abs($cold.To - $hit.At) -le 1 } elseif ($finished.At - $hit.At -gt 1) { $false }) $(if ($cold.To) { '{0:0.0} s after it' -f ($cold.To - $hit.At) } else { 'it stays' })
    }
}
