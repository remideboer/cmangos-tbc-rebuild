# 6.342 Eye of Gruul: one heal in fifty makes the next one 450 mana cheaper.
@{
    Account = 'tester16'; Character = 'Trancer'; NeedsCommit = 'b556316f'
    Seconds = 330
    Patience = 5 # the bandit goes on: no logout, the client is closed
    Casts = $false
    Helpers = @{ F5 = '/cast [target=player] Renew(Rank 1)'; F6 = '/cast [target=player] Flash Heal' }
    Watch = @{ cast = $true; own = $true; rage = $true; auras = $true; log = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 1650; Observe = @{ name = 'luck'; cond = 'buff'; who = 'player'; spell = 'Healing Trance'; seconds = 270; setup = 'Healing Trance did not come; it is a matter of luck' } }
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'spend'; cond = 'faded'; who = 'player'; spell = 'Healing Trance'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'How often it comes'
    Judge = {
        $luck = Step 'luck'; $spend = Step 'spend'
        if (!$luck -or !$luck.Met) { return }
        Check 'Healing Trance comes from Renew' $true ('{0:0} s after the first Renew' -f ($luck.To - $luck.From))
        if (!$spend) { return }
        Check 'The next heal takes it away' $spend.Met "$((Held 'buffs' $spend.To).F.names)"
        if (!$spend.Met) { return }
        # What the mana did in the moment of that heal. The last Renew can still have been under way: it costs 30, and then nothing.
        $lost = 0; $last = Held 'rage' ($spend.To - 1.5)
        foreach ($line in @(Lines 'rage' | Where-Object { $_.At -gt $spend.To - 1.5 -and $_.At -le $spend.To + 0.7 })) { $lost = [math]::Max($lost, [int] $last.F.now - [int] $line.F.now); $last = $line }
        $flash = @(Lines 'cast' 'Flash Heal' | Where-Object { [math]::Abs($_.At - $spend.To) -le 0.8 }).Count
        Check 'and costs 450 mana less' $(if ($flash) { $lost -le 120 } else { $null }) $(if ($flash) { "$lost mana for Flash Heal" } else { "$lost mana, spent by Renew" })
    }
}
