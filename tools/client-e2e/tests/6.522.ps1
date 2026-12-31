# 6.522 After Play the action bars show only the spells of the companion, and after playing back only those of the main (D-107).
# Then a spell on two buttons that the server emptied: it is still there after another change.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$play = "/run SendAddonMessage('CompanionBar','PlayAs;1','WHISPER',UnitName('player'))"
@{
    Account = 'tester38'; Character = 'Playactor'; NeedsCommit = '73dde14c'
    Seconds = 130
    Patience = 30
    Casts = $false
    # The packets of the main: this one must never be among them.
    PacketsUntil = 'CMSG_SET_ACTION_BUTTON'
    Helpers = @{ F2 = '/say .companion summon Understudy'; F3 = $play
        F4 = '/run for i=1,60 do if GetSpellName(i,"spell")=="Arcane Intellect" then PickupSpell(i,"spell") PlaceAction(5) ClearCursor() PickupSpell(i,"spell") PlaceAction(9) ClearCursor() return end end' }
    Watch = @{ bars = $true; chat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'play'; cond = 'unit'; who = 'player'; unit = 'Understudy'; seconds = 30; setup = 'I did not become Understudy' } }
        LookFor 'mage' 5
        PressOnce 'F4' 'place' 2
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'return'; cond = 'unit'; who = 'player'; unit = 'Playactor'; seconds = 30; setup = 'I did not become Playactor again' } }
        LookFor 'main' 5
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'again'; cond = 'unit'; who = 'player'; unit = 'Understudy'; seconds = 30; setup = 'the second change failed' } }
        LookFor 'kept' 5
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'end'; cond = 'unit'; who = 'player'; unit = 'Playactor'; seconds = 30 } }
        LookFor 'last' 5
    )
    NotProven = 'A click on Play in the menu of the portrait; the script sends what that click sends', 'Dragging a spell with the mouse; the script calls what the drag calls',
        'That no empty button is saved with a character: CompanionSwapActionBarTest has it', 'The bars after a restart of the server'
    Problem = {
        $load = Step 'load'; $mage = Step 'mage'; $place = Step 'place'
        $six = 'names=1:Shadow Bolt/2:Demon Skin/3:Immolate/4:Corruption/5:Curse of Weakness/6:Life Tap'
        if ($load -and (Held 'bars' $load.To).Text -notlike "*$six") { "the start bar of Playactor is another one: $((Held 'bars' $load.To).Text)" }
        elseif ($mage -and $place -and (Held 'bars' $place.To).Text -eq (Held 'bars' $mage.To).Text) { 'the spell was not placed' }
    }
    Judge = {
        $six = '1:Shadow Bolt/2:Demon Skin/3:Immolate/4:Corruption/5:Curse of Weakness/6:Life Tap'
        $two = '1:Fireball/2:Frostbolt'
        $on = { param($name) $step = Step $name; if ($step) { (Held 'bars' $step.To).F } }
        $mage = & $on 'mage'; $main = & $on 'main'; $kept = & $on 'kept'; $last = & $on 'last'
        if (!$mage) { return }
        Check 'After Play: only the spells of the companion' ($mage.who -eq 'Understudy' -and $mage.names -eq $two) $mage.names
        if (!$main) { return }
        Check 'After playing back: only my own spells' ($main.who -eq 'Playactor' -and $main.names -eq $six) $main.names
        if (!$kept) { return }
        Check 'The two buttons that I filled are still there after another change' ($kept.names -eq "$two/5:Arcane Intellect/9:Arcane Intellect") $kept.names
        if (!$last) { return }
        Check 'And after the last change only my own spells again' ($last.names -eq $six) $last.names
        Check 'The client saves nothing on the bars of Playactor' $(if ($Packets -match 'CMSG_SET_ACTION_BUTTON') { $false } elseif ($Packets -match 'SMSG_') { $true }) 'recent_packets of Playactor'
    }
}
