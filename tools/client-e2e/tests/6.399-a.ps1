# 6.399 Commoner heals Orcspeaker of the other faction with Flash Heal. This is the part of Commoner.
@{
    Account = 'tester21'; Character = 'Commoner'; NeedsCommit = '810076b4'
    Seconds = 330
    Patience = 30
    Helpers = @{ F2 = '/invite Orcspeaker'; F4 = '/target Orcspeaker'; F9 = '/run LeaveParty()' }
    Watch = @{ talk = $true; member = $true; log = $true; cast = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 60000; WaitFor = 'ready'; Observe = @{ name = 'group'; cond = 'member'; unit = 'Orcspeaker'; seconds = 230; setup = 'no group, see 6.398' } }
        @{ Keys = @('F4'); Every = 1000; WaitFor = 'tapped'; Observe = @{ name = 'select'; cond = 'target'; unit = 'Orcspeaker'; full = 0; seconds = 45; setup = 'Orcspeaker cannot be selected' } }
        @{ Keys = @('1'); Every = 6000; Observe = @{ name = 'heal'; cond = 'cast'; spell = 'Flash Heal'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 5; seconds = 7 } }
        @{ Keys = @('F9'); Every = 60000; Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The look of the group window; see the pictures'
    Judge = {
        $step = Step 'heal'
        if (!$step) { return }
        $heal = First @(Lines 'log' 'SPELL_HEAL', 'spell=Flash Heal', 'by=Commoner', 'to=Orcspeaker')
        Check 'Flash Heal works on Orcspeaker' ([bool] $heal) "$($heal.Text) $((Last @(Lines 'error')).Text)"
        if (!$heal) { return }
        $had = Held 'member' ($heal.At - 0.6); $after = First @(Lines 'member' | Where-Object { $_.At -gt $heal.At - 0.6 -and [int] $_.F.health -gt [int] $had.F.health + 50 })
        $end = Step 'stay'
        # What comes back by itself is some 12 at a time.
        $rise = if ($after) { [int] $after.F.health - [int] $had.F.health }
        Check 'and the bar in the group window rises by that amount' $(if ($after) { [math]::Abs($rise - [int] $heal.F.amount) -le 30 } elseif ($end) { $false }) "$rise health, the log says $($heal.F.amount)"
    }
}
