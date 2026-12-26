# 6.211 Shield Block ends with the first blow that it blocks, also within its 5 seconds.
@{
    Account = 'tester3'; Character = 'Revenge'; NeedsCommit = 'a0b7e1be'
    Place = @{ map = 0; x = -9663.0; y = -9.6; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 260
    Patience = 30
    Helpers = @{ F9 = '/target Defias Bandit'; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/cast Bloodrage' }
    Watch = @{ auras = $true; stance = $true; plates = $true; log = $true; cast = $true; own = $true; enemy = 'Defias Bandit' }
    Steps = @(
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'stance'; cond = 'stance'; form = 2; seconds = 30; setup = 'no Defensive Stance' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Bandit'; full = 0; seconds = 30; clear = 'F9'; setup = 'no bandit' } }
        @{ Keys = @('W:300', 'F8'); Every = 600; Observe = @{ name = 'attacked'; cond = 'log'; kind = 'SWING_'; by = 'by=Defias Bandit'; seconds = 40; setup = 'the bandit did not attack' } }
        # Nobody blocks what comes from behind.
        @{ Keys = @('A:100', 'F8'); Every = 500; After = 1800; Observe = @{ name = 'face'; cond = 'ahead'; seconds = 30; setup = 'could not turn to the bandit' } }
        @{ Keys = @('F8', 'F6', '4'); Every = 1500; Observe = @{ name = 'block'; cond = 'buff'; who = 'player'; spell = 'Shield Block'; seconds = 40; setup = 'no Shield Block' } }
        @{ Keys = @('F8', '4'); Every = 1500; Observe = @{ name = 'more'; cond = 'wait'; wait = 40; seconds = 42 } }
        # Not judged: a dead bandit lets the character log out.
        @{ Keys = @('F7', '3'); Every = 1200; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'Two blows with Improved Shield Block'
    Problem = { OtherAttacker 'Defias Bandit' }
    Judge = {
        $blocks = @(Lines 'log' 'SWING_', 'to=Revenge' | Where-Object { $_.F.how -eq 'BLOCK' -or $_.F.blocked -gt 0 })
        $from = $null; $late = @(); $good = @()
        foreach ($state in Lines 'buffs') {
            $on = ($state.F.names -split '/') -contains 'Shield Block'
            if ($on -and $null -eq $from) { $from = $state.At }
            elseif (!$on -and $null -ne $from) {
                $block = First @($blocks | Where-Object { $_.At -ge $from - 0.1 -and $_.At -le $state.At + 0.5 })
                if ($block) { $stay = [math]::Max(0, $state.At - $block.At); if ($stay -gt 1) { $late += $stay } else { $good += $stay } }
                $from = $null
            }
        }
        $seen = @($late) + @($good)
        Check 'It is gone after the first block' $(if ($seen.Count) { !$late.Count }) "$($seen.Count) times, at most $('{0:0.0}' -f ($seen | Measure-Object -Maximum).Maximum) s later"
    }
}
