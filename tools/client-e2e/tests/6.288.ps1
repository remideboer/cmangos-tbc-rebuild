# 6.288 Holy Shield hurts the enemy with every block, and never with an own blow.
$enemy = 'Talbuk Thorngrazer'
@{
    Account = 'tester12'; Character = 'Thornguard'; NeedsCommit = '6f19d4cb'
    Seconds = 250
    Patience = 5 # the talbuk stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F5 = '/cast Seal of Righteousness'; F6 = '/cast Judgement'; F8 = '/startattack' }
    Watch = @{ log = $true; cast = $true; own = $true; enemy = $enemy; plates = $true }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Ahead) + @(
        # The talbuk walks on while the paladin comes nearer; Judgement brings it from 10 yards.
        @{ Keys = @('F5', 'F6', 'F6', 'F8', 'W:150'); Every = 1600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Thornguard'; seconds = 40; setup = 'no blow on the talbuk' } }
        # No steps: the talbuk comes along by itself, and a paladin who walks past it blocks nothing.
        @{ Keys = @('2', 'F8'); Every = 900; Observe = @{ name = 'blocks'; cond = 'wait'; wait = 45; seconds = 47 } }
    )
    NotProven = 'The shield of light'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        $blocks = Step 'blocks'
        if (!$blocks) { return }
        $holy = @(Lines 'log' 'spell=Holy Shield', 'by=Thornguard', "to=$enemy" | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $blocked = @(Lines 'log' "by=$enemy", 'to=Thornguard' | Where-Object { $_.F.blocked -or $_.F.how -eq 'BLOCK' })
        $lone = @($holy | Where-Object { $at = $_.At; !@($blocked | Where-Object { [math]::Abs($_.At - $at) -le 0.6 }).Count })
        Check 'A block hurts the talbuk' $(if ($holy.Count) { $true } elseif ($blocked.Count -ge 5) { $false }) "$($holy.Count) times with $($blocked.Count) blocks"
        if ($holy.Count) { Check 'and only a block does' (!$lone.Count) "$($lone.Count) times without a block" }
    }
}
