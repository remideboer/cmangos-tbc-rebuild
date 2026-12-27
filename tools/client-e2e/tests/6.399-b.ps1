# 6.399 Commoner heals Orcspeaker of the other faction with Flash Heal. This is the part of Orcspeaker.
@{
    Account = 'tester22'; Character = 'Orcspeaker'; NeedsCommit = '810076b4'
    Seconds = 200
    Patience = 30
    Helpers = @{ F2 = "/run AcceptGroup() StaticPopup_Hide('PARTY_INVITE')" }
    Watch = @{ talk = $true; member = $true; log = $true; own = $true; chat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'ready'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @(); Observe = @{ name = 'asked'; cond = 'talk'; say = 'invite'; from = 'Commoner'; seconds = 40; setup = 'no invitation, see 6.398' } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'group'; cond = 'member'; unit = 'Commoner'; seconds = 20; setup = 'no group, see 6.398' } }
        # Life Tap, three times.
        @{ Keys = @('1'); Every = 2300; Observe = @{ name = 'tapped'; cond = 'wait'; wait = 8; seconds = 10.5 } }
        @{ Keys = @(); Observe = @{ name = 'healed'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Flash Heal'; by = 'by=Commoner'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The number above the head'
    Problem = {
        $tap = Step 'tapped'
        if ($tap -and [int] (Held 'own' $tap.To).F.health -gt [int] (Held 'own' $tap.From).F.health - 250) { 'Life Tap took too little health to heal' }
    }
    Judge = {
        $step = Step 'healed'
        if (!$step) { return }
        $heal = First @(Lines 'log' 'SPELL_HEAL', 'spell=Flash Heal', 'by=Commoner')
        Check 'The heal of Commoner arrives' $step.Met "$($heal.Text)"
        if (!$heal) { return }
        $had = Held 'own' ($heal.At - 0.6); $after = First @(Lines 'own' | Where-Object { $_.At -gt $heal.At - 0.6 -and [int] $_.F.health -gt [int] $had.F.health + 50 })
        $rise = if ($after) { [int] $after.F.health - [int] $had.F.health }
        Check 'and the health rises by that amount' $(if ($after) { [math]::Abs($rise - [int] $heal.F.amount) -le 30 } elseif (Step 'end') { $false }) "$rise health, the log says $($heal.F.amount)"
    }
}
