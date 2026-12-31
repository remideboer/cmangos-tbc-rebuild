# 6.509 A part of a stack dropped on the portrait of a companion, and a whole stack on the frame of the target, are in its bags at once.
# At a practice dummy, where nobody strikes. The add-on CompanionPartyBar must be the one that gives a dropped item.
# After a start of the world without 6.511, which gives away five pieces of the food: the last check needs a whole stack.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester38'; Character = 'Almsgiver'; NeedsCommit = '7cfbf615'
    Patience = 30
    Casts = $false
    Goods = $true
    Seconds = 90
    Helpers = @{ F2 = '/say .companion summon Haversack'; F3 = '/run ClientE2E_Give(22829, "portrait1", 2)'; F4 = '/target Haversack'; F5 = '/run ClientE2E_Give(8952, "target")' }
    Watch = @{ items = @{ used = 8952; made = 22829 }; cursor = $true; chat = $true; who = $true; traded = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        @{ Keys = @('F3'); Every = 900; Observe = @{ name = 'part'; cond = 'wait'; wait = 5; seconds = 8 } }
        @{ Keys = @('F4'); Every = 900; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Haversack'; seconds = 10; setup = 'the companion was not selected' } }
        @{ Keys = @('F5'); Every = 900; Observe = @{ name = 'whole'; cond = 'wait'; wait = 5; seconds = 8 } }
    )
    NotProven = 'A drop on the companion itself in the world (6.508): that needs the mouse', 'Dragging with the mouse; the script calls what the frames call'
    Problem = {
        $gone = First @(Lines 'pressed' @('done=0') | Where-Object { $_.F.what -match '^(give|pack) |^CompanionPartyBar' })
        if ($gone) { "$($gone.F.what): $($gone.F.why); is the new add-on CompanionPartyBar there?" }
    }
    Judge = {
        $here = Step 'here'; $part = Step 'part'; $whole = Step 'whole'
        if (!$part) { return }
        $goods = { param($name) $at = @($definition.Steps | ForEach-Object { $_.Observe.name }).IndexOf($name)
            $told = @([regex]::Matches($Packets, "(?m)^goods step=$at at=\d+ who=[^\r\n]*?Haversack/(\d+)")); if ($told.Count) { [int] $told[-1].Groups[1].Value } }
        $was = Held 'items' $here.To; $now = Held 'items' $part.To
        Check 'On the portrait: two of the five potions go' ([int] $was.F.made - [int] $now.F.made -eq 2) "$($was.F.made) -> $($now.F.made)"
        # Row 6.508b: the add-on says it after the server has passed the item on.
        $told = { param($step) @(Lines 'traded' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To + 0.5 }) }
        $line = @(& $told $part)
        Check 'The chat says once that two potions went to Haversack, with a link' ($line.Count -eq 1 -and $line[0].Text -match 'link=1;text=Traded \[Super Healing Potion\]x2 with Haversack\.$') "$($line.Text -join ' / ')"
        $a = & $goods 'here'; $b = & $goods 'part'
        Check 'and Haversack has them' $(if ($null -ne $a -and $null -ne $b) { $b -eq $a + 1 }) "$a -> $b stacks"
        if (!$whole) { return }
        $end = Held 'items' $whole.To; $c = & $goods 'whole'
        Check 'On the target frame: all the food goes' ([int] $now.F.used -gt 0 -and [int] $end.F.used -eq 0) "$($now.F.used) -> $($end.F.used)"
        # Less than twenty: 6.511 gave the first five away, and the rest joins those in their stack. The world only counts stacks.
        Check 'and Haversack has it' $(if ($null -ne $b -and $null -ne $c -and ($c -gt $b -or $now.F.used -eq 20)) { $c -gt $b }) "$b -> $c stacks"
        $line = @(& $told $whole)
        Check 'The chat says once that all the food went to Haversack' ($line.Count -eq 1 -and $line[0].Text -match "link=1;text=Traded \[Roasted Quail\]x$($now.F.used) with Haversack\.`$") "$($line.Text -join ' / ')"
        Check 'Nothing is left on the cursor' ((Held 'cursor' $whole.To).F.on -eq 0) (Held 'cursor' $whole.To).Text
    }
}
