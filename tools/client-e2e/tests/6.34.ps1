# 6.34 Who heals a companion in its fight is on the list of the enemy, with half of the health that he gave.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester32'; Character = 'Votary'; NeedsCommit = '4f24308a'
    Seconds = 150
    Patience = 5 # the lion stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Comforter'; F4 = '/say .threat'; F5 = '/target Comforter'; F8 = '/petattack'; F9 = "/target $enemy"; F10 = '/target [target=pettarget]' }
    Watch = @{ log = $true; chat = $true; cast = $true; pet = $true; ally = 'Comforter'; who = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        # Flash Heal rank 2 gives about 300. It must miss more than that, or a part of the heal gives no threat.
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'bitten'; cond = 'petlow'; at = 55; seconds = 80; setup = 'the lion did not wound the companion' } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'before'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F5'); Every = 900; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Comforter'; seconds = 10; setup = 'the companion was not selected' } }
        @{ Keys = @('3'); Every = 60000; Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Flash Heal'; to = 'to=Comforter'; seconds = 8; setup = 'Flash Heal was not finished' } }
        # By its name the lion was not found any more (round 27): it stood behind the priest. Not /assist: with assistAttack on, the priest strikes too (round 28).
        @{ Keys = @('F10'); Every = 700; Observe = @{ name = 'back'; cond = 'target'; unit = $enemy; full = 0; seconds = 10; setup = 'the lion was not selected again' } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'list'; cond = 'chat'; text = 'Threat on'; seconds = 8; setup = 'no answer to .threat' } }
        @{ Keys = @(); Observe = @{ name = 'read'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'More than one enemy: they share the threat'
    Problem = {
        $list = Step 'list'
        if ($list -and @(Lines 'log' 'by=Votary', '_DAMAGE' | Where-Object At -le $list.To).Count) { 'the priest did damage itself' }
        elseif ($list -and @(Lines 'log' 'SPELL_HEAL;spell=Flash Heal', 'to=Comforter' | Where-Object At -le $list.To).Count -ne 1) { 'not one Flash Heal but more' }
    }
    Judge = {
        $heal = First (Lines 'log' 'SPELL_HEAL;spell=Flash Heal', 'to=Comforter'); $list = Step 'list'; $before = Step 'before'
        if (!$heal -or !$list -or !$list.Met -or !(Step 'read')) { return }
        $early = @(Threats | Where-Object { $_.At -ge $before.From -and $_.At -lt $heal.At -and $_.Value -gt 0 })
        Check 'I was not on the list before' (!$early.Count) "$($early.Count) times"
        $told = Last @(Threats | Where-Object At -ge $list.From)
        Check 'The heal puts me on the list' ([bool] $told) $(if ($told) { "You $($told.Value)" } else { 'You is not on it' })
        $missing = (Held 'pet' ($heal.At - 0.2)).F
        $room = [int] $missing.max * (100 - [int] $missing.health - 1) / 100
        # The bites between the last look and the heal make the room larger, never smaller.
        if ($told) { Check 'with half of the health I gave' $(if ($room -ge $heal.F.amount) { [math]::Abs($told.Value - $heal.F.amount / 2) -le 2 }) "$($told.Value) threat for $($heal.F.amount) health, $([int] $room) was missing" }
    }
}
