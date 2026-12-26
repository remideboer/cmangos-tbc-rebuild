# 6.92 Crusader on a sword: in its tooltip, and now and then strength for 15 seconds: 100 up to level 60, 60 at level 70 (6.332). First half of 6.93: a sharpening stone gives 12 damage.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester8'; Character = 'Crusader'; NeedsCommit = '046f4d30'
    Seconds = 365
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/cast Enchanting'; F4 = "/script for i = 1, GetNumCrafts() do if GetCraftInfo(i) == 'Enchant Weapon - Crusader' then DoCraft(i) end end`n/use 16"; F3 = "/use Adamantite Sharpening Stone`n/use 16"; F7 = '/startattack'; F9 = '/targetenemy' }
    Watch = @{ sheet = $true; tips = @(16); auras = $true; cast = $true; bag = @(16207, 14344, 12811, 23529) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'plain'; cond = 'wait'; wait = 14; seconds = 18 } }
        # /cast does not know an enchant; the window of the craft does.
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'window'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F4'); Every = 9000; Observe = @{ name = 'enchant'; cond = 'cast'; spell = 'Enchant Weapon - Crusader'; seconds = 28; setup = 'the enchant was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'enchanted'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'sharp'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in front' } }
        @{ Keys = @('F7'); Every = 3000; Observe = @{ name = 'holy'; cond = 'buff'; who = 'player'; spell = 'Holy Strength'; seconds = 240; setup = 'no Holy Strength in four minutes' } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'faded'; who = 'player'; spell = 'Holy Strength'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'How often it comes', 'The glow of the sword'
    Judge = {
        $plain = Step 'plain'; $sharp = Step 'sharp'
        $tip = if ($sharp) { (Held 'tip16' $sharp.To).Text }
        Check '6.92 The sword says Crusader' $(if ($tip) { $tip -match '/Crusader/' }) "$tip"
        $a = (Held 'sheet' $plain.To).F; $b = (Held 'sheet' $sharp.To).F
        Check '6.93 The stone gives 12 damage' $(if ($a -and $b) { [math]::Abs($b.low - $a.low - 12) -le 1 -and [math]::Abs($b.high - $a.high - 12) -le 1 }) "$($a.low)-$($a.high) to $($b.low)-$($b.high)"
        $holy = First @(Spans 'buffs' 'Holy Strength')
        if (!$holy) { return }
        # The sheet is only written when it changes.
        $during = Held 'sheet' ($holy.From + 5)
        Check '6.332 Holy Strength gives 60 strength at level 70' $(if ($during -and $a) { $during.F.strength - $a.strength -eq 60 }) "$($a.strength) to $($during.F.strength)"
        # A second time during the first one makes it longer.
        Check '6.92 It lasts 15 seconds' $(if ($holy.To) { $holy.To - $holy.From -ge 14 }) $(if ($holy.To) { '{0:0.0} s' -f ($holy.To - $holy.From) } else { 'it stayed to the end' })
    }
}
