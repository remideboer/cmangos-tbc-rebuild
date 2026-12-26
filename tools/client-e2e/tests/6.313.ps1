# 6.313 A new seal takes the place of every other one, and the Judgement uses the last. 6.319: Blessing of Light and Flash of Light.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = '09029298'
    Seconds = 170
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F6 = '/cancelaura Blessing of Light' }
    Watch = @{ log = $true; auras = $true; own = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 7; seconds = 30; clear = 'F9'; setup = 'no dummy within the range of Judgement' } }
        @{ Keys = @('6'); Every = 1700; Observe = @{ name = 'Seal of Blood'; cond = 'buff'; who = 'player'; spell = 'Seal of Blood'; seconds = 12; setup = 'no Seal of Blood' } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'Seal of Vengeance'; cond = 'buff'; who = 'player'; spell = 'Seal of Vengeance'; seconds = 12; setup = 'no Seal of Vengeance' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'Seal of Command'; cond = 'buff'; who = 'player'; spell = 'Seal of Command'; seconds = 12; setup = 'no Seal of Command' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'Seal of Light'; cond = 'buff'; who = 'player'; spell = 'Seal of Light'; seconds = 12; setup = 'no Seal of Light' } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'vengeance'; cond = 'buff'; who = 'player'; spell = 'Seal of Vengeance'; seconds = 12; setup = 'no Seal of Vengeance' } }
        @{ Keys = @('6'); Every = 1700; Observe = @{ name = 'blood'; cond = 'buff'; who = 'player'; spell = 'Seal of Blood'; seconds = 12; setup = 'no Seal of Blood' } }
        # It can miss, and has a cooldown of ten seconds.
        @{ Keys = @('6', '7', '7', '7', '7', '7', '7'); Every = 1700; Observe = @{ name = 'judgement'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Judgement of '; by = 'by=Commander'; seconds = 40 } }
        @{ Keys = @('F8', 'F6'); Every = 700; Observe = @{ name = 'plain'; cond = 'faded'; who = 'player'; spell = 'Blessing of Light'; seconds = 8; setup = 'Blessing of Light stays' } }
        @{ Keys = @('9'); Every = 1700; Observe = @{ name = 'heals'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('8'); Every = 1700; Observe = @{ name = 'blessing'; cond = 'buff'; who = 'player'; spell = 'Blessing of Light'; seconds = 12 } }
        @{ Keys = @('9'); Every = 1700; Observe = @{ name = 'more'; cond = 'wait'; wait = 14; seconds = 17 } }
    )
    NotProven = 'Whether a seal goes with its Judgement', 'Holy Light'
    Judge = {
        foreach ($seal in 'Seal of Blood', 'Seal of Vengeance', 'Seal of Command', 'Seal of Light', 'vengeance', 'blood') {
            $step = Step $seal
            if ($step -and $step.Met) {
                $want = switch ($seal) { 'vengeance' { 'Seal of Vengeance' } 'blood' { 'Seal of Blood' } default { $seal } }
                $worn = @("$((Held 'buffs' ($step.To + 0.5)).F.names)" -split '/' | Where-Object { $_ -like 'Seal of *' })
                Check "Only $want$(if ($want -cne $seal) { ' again' })" ($worn.Count -eq 1 -and $worn[0] -eq $want) ($worn -join '/')
            }
        }
        $judged = Step 'judgement'
        if ($judged) {
            $first = First @(Lines 'log' 'SPELL_DAMAGE;spell=Judgement of ', 'by=Commander')
            Check 'The Judgement is that of Blood' $(if ($first) { $first.F.spell -eq 'Judgement of Blood' }) "$($first.F.spell)"
        }
        # A critical heal is half as much again.
        $heals = @('heals', 'more' | ForEach-Object { $step = Step $_; if ($step) { ,@(Lines 'log' 'SPELL_HEAL;spell=Flash of Light', 'by=Commander' | Where-Object { $_.At -gt $step.From + 0.3 -and $_.At -le $step.To } | ForEach-Object { $_.F.amount / $(if ($_.F.crit) { 1.5 } else { 1 }) }) } })
        $blessing = Step 'blessing'
        if ($blessing) {
            $enough = $blessing.Met -and $heals.Count -eq 2 -and $heals[0].Count -ge 3 -and $heals[1].Count -ge 3
            $less = ($heals[0] | Measure-Object -Average).Average; $much = if ($heals.Count -eq 2) { ($heals[1] | Measure-Object -Average).Average }
            # The blessing has 185 for it. It counts like other healing: 1.5 of 3.5 seconds, so 79. Each heal rolls 54 wide.
            Check 'Blessing of Light makes Flash of Light stronger' $(if ($enough) { [math]::Abs($much - $less - 79) -le 40 }) ('{0:0} to {1:0}' -f $less, $much)
        }
    }
}
