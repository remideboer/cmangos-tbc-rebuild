# 6.355 Mind Control: the keys move the wizard and the priest stands still. After it the wizard is an enemy again.
$enemy = 'Defias Rogue Wizard'
@{
    Account = 'tester16'; Character = 'Mindbender'; NeedsCommit = '52a81f3b'
    Seconds = 230
    Patience = 5 # the wizard attacks at the end: no logout, the client is closed
    # The client names the wizard as its mover, and the next walking is that of the wizard.
    PacketsKeep = $true
    PacketsUntil = '(?s)CMSG_CAST_SPELL.*CMSG_SET_ACTIVE_MOVER.*MSG_MOVE_START_FORWARD'
    Helpers = @{ F9 = "/target $enemy"; F5 = '/stopcasting' }
    Watch = @{ log = $true; cast = $true; own = $true; pet = $true; petbar = $true; bars = $true; position = $true; enemy = $enemy; plates = $true }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Turn) + @(
        # The spell takes 3 seconds, and it can be resisted.
        @{ Keys = @('1'); Every = 4500; Observe = @{ name = 'control'; cond = 'petspell'; spell = 'Frostbolt'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('W:1200'); Every = 60000; Observe = @{ name = 'lead'; cond = 'wait'; wait = 5; seconds = 7 } }
        # Without a stop the spell is over after a minute.
        @{ Keys = @('F5'); Every = 3000; Observe = @{ name = 'stop'; cond = 'pet'; on = $false; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'revenge'; cond = 'log'; kind = '_'; by = "by=$enemy"; to = 'to=Mindbender'; seconds = 20 } }
        @{ Keys = @('W:600'); Every = 60000; Observe = @{ name = 'own'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The view of the camera, and a fight of the wizard with another Defias'
    Problem = {
        if ((Step 'control') -and !(Step 'control').Met -and !@(Lines 'cast' 'succeeded;spell=Mind Control').Count) { 'Mind Control never went off' }
        else { OtherAttacker $definition.Watch.enemy }
    }
    Judge = {
        $control = Step 'control'; $lead = Step 'lead'; $stop = Step 'stop'; $revenge = Step 'revenge'; $own = Step 'own'
        if (!$control) { return }
        $resisted = @(Lines 'log' 'SPELL_MISSED;spell=Mind Control').Count
        $casts = @(Lines 'cast' 'succeeded;spell=Mind Control').Count
        Check 'The wizard obeys' $(if ($control.Met) { $true } elseif ($casts -gt $resisted) { $false }) "$casts casts, $resisted resisted"
        if (!$control.Met) { return }
        $bar = "$((Held 'petbar' $control.To).F.names)"
        Check 'with an attack and Frostbolt on the bar' ($bar -match 'ATTACK' -and $bar -match 'Frostbolt') $bar
        if ($lead) {
            $was = Held 'position' $lead.From; $is = Held 'position' $lead.To
            Check 'The keys do not move the priest' ($was.Text -eq $is.Text) "$($was.Text) to $($is.Text)"
            $taken = $Packets -match '(?s)CMSG_CAST_SPELL.*CMSG_SET_ACTIVE_MOVER'
            $lost = $Packets -match '\(gap\)'
            Check 'The client takes over the wizard' $(if ($taken) { $true } elseif (!$lost) { $false }) 'CMSG_SET_ACTIVE_MOVER after the cast'
            if ($taken) { Check 'and walks with it' $(if ($Packets -match $definition.PacketsUntil) { $true } elseif (!$lost) { $false }) 'MSG_MOVE_START_FORWARD after that' }
        }
        if ($stop) { Check 'The control stops' ($stop.Met -and !"$((Held 'petbar' ($stop.To + 0.3)).F.names)") $(if ($stop.Met) { '{0:0.0} s' -f ($stop.To - $stop.From) } else { 'it stays' }) }
        if ($stop -and $stop.Met -and $revenge) { Check 'and the wizard attacks the priest' $revenge.Met $(if ($revenge.Met) { '{0:0.0} s later' -f ($revenge.To - $stop.To) } else { 'never' }) }
        if ($stop -and $stop.Met -and $own) {
            $was = Held 'position' $own.From; $is = Held 'position' $own.To
            Check 'The keys move the priest again' ($was.Text -ne $is.Text) "$($was.Text) to $($is.Text)"
        }
    }
}
