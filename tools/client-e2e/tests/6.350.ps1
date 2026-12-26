# 6.350 The combat log names each Judgement after its seal (D-52).
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = 'e2f1c571'
    Seconds = 400
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; auras = $true; markStacks = 'Holy Vengeance'; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'rested'; mana = 1300; seconds = 200; setup = 'too little mana' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('1', 'F7'); Every = 1700; Observe = @{ name = 'command'; cond = 'log'; kind = 'SWING_'; by = 'by=Commander'; seconds = 20; setup = 'no blow on the dummy' } }
        @{ Keys = @('1', '7', '7'); Every = 1700; Observe = @{ name = 'judge command'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Judgement'; by = 'by=Commander'; seconds = 30 } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'vengeance'; cond = 'stacks'; who = 'target'; spell = 'Holy Vengeance'; count = 1; seconds = 60; setup = 'no Holy Vengeance' } }
        @{ Keys = @('5', '7', '7'); Every = 1700; Observe = @{ name = 'judge vengeance'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Judgement'; by = 'by=Commander'; seconds = 30 } }
        @{ Keys = @('6'); Every = 1700; Observe = @{ name = 'blood'; cond = 'buff'; who = 'player'; spell = 'Seal of Blood'; seconds = 12; setup = 'no Seal of Blood' } }
        @{ Keys = @('6', '7', '7'); Every = 1700; Observe = @{ name = 'judge blood'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Judgement'; by = 'by=Commander'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Judgement of Righteousness'
    Judge = {
        foreach ($seal in 'command', 'vengeance', 'blood') {
            $step = Step "judge $seal"
            if (!$step) { continue }
            $hit = First @(Lines 'log' 'SPELL_DAMAGE;spell=Judgement', 'by=Commander' | Where-Object At -ge $step.From)
            $want = 'Judgement of ' + $seal.Substring(0, 1).ToUpper() + $seal.Substring(1)
            Check "The log says $want" $(if ($hit) { $hit.F.spell -eq $want }) "$($hit.F.spell): $($hit.F.amount)"
        }
    }
}
