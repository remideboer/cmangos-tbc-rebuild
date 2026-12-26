# 6.201 Spell Reflection sends the Fireball of a Bonechewer Evoker back, once.
$enemy = 'Bonechewer Evoker'
@{
    Account = 'tester14'; Character = 'Mirror'; NeedsCommit = 'a0b7e1be'
    Seconds = 365
    Patience = 30
    Helpers = @{ F2 = '/cast Bloodrage'; F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; enemyCast = $true; auras = $true; plates = $true; near = $true; own = $true; enemy = $enemy }
    Steps = @(
        & (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Star
        # Spell Reflection asks for 25 rage; its button is dark without.
        @{ Keys = @('F7', 'F2', 'W:150'); Every = 900; Observe = @{ name = 'rage'; cond = 'lit'; button = 1; seconds = 50; setup = 'not enough rage' } }
        @{ Keys = @(); Observe = @{ name = 'cast'; cond = 'casting'; spell = 'Fireball'; left = 1.3; seconds = 40; setup = 'the Evoker cast no Fireball' } }
        @{ Keys = @('1'); Every = 300; Observe = @{ name = 'mirror'; cond = 'buff'; who = 'player'; spell = 'Spell Reflection'; seconds = 3; setup = 'no Spell Reflection' } }
        @{ Keys = @(); Observe = @{ name = 'back'; cond = 'log'; spell = 'spell=Fireball'; seconds = 6; setup = 'no Fireball came' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'next'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Fireball'; to = 'to=Mirror'; seconds = 40 } }
        # Not judged: a dead Evoker lets the character log out.
        @{ Keys = @('F7', 'W:150', 'F9'); Every = 1200; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 50 } }
    )
    NotProven = 'The word Reflect on the screen: the client writes no line for it', 'The flight of the bolt back; see the pictures', 'A debuff that is sent back'
    Problem = {
        $mirror = First @(Spans 'buffs' 'Spell Reflection')
        $first = First @(Lines 'log' 'spell=Fireball' | Where-Object { $mirror -and $_.At -ge $mirror.From })
        if ($mirror -and $mirror.To -and (!$first -or $first.At -gt $mirror.To + 0.7) -and $mirror.To - $mirror.From -gt 4.5) { 'the 5 seconds were over before the Fireball' }
        elseif ($first -and $first.Text -match 'how=(RESIST|MISS)') { 'the Fireball missed' }
    }
    Judge = {
        $mirror = First @(Spans 'buffs' 'Spell Reflection')
        if (!$mirror) { return }
        $first = First @(Lines 'log' 'spell=Fireball' | Where-Object { $_.At -ge $mirror.From })
        Check 'The Fireball is reflected' $(if ($first) { $first.F.how -eq 'REFLECT' -or $first.F.to -eq 'Bonechewer Evoker' }) $first.Text
        if (!$first) { return }
        $burned = First @(Lines 'log' 'SPELL_DAMAGE', 'spell=Fireball', 'to=Bonechewer Evoker' | Where-Object At -ge ($first.At - 0.2))
        Check 'It hits the Evoker' $(if ($burned) { $burned.At - $first.At -le 3 } elseif ($finished.At - $first.At -gt 4) { $false }) $(if ($burned) { "$($burned.F.amount)" } else { 'no damage' })
        Check 'Spell Reflection is used up' $(if ($mirror.To) { [math]::Abs($mirror.To - $first.At) -le 0.7 } elseif ($finished.At - $first.At -gt 1) { $false }) $(if ($mirror.To) { '{0:0.0} s later' -f ($mirror.To - $first.At) } else { 'it stayed' })
        $next = Step 'next'
        Check 'The next Fireball hits the warrior' $(if ($next -and $next.Met) { $true }) $(if ($next -and $next.Met) { 'yes' } else { 'none seen' })
    }
}
