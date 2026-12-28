# 6.476 A companion does not appear behind a wall (D-86). The character stands with the back to the inn of Goldshire, so that her place is
# inside. There may be no wall in between: Holy Light has to reach her. Then the same on the open square, where she stands a yard away.
@{
    Account = 'tester34'; Character = 'Cornered'; NeedsCommit = 'b72b40b3'
    Place = @{ map = 0; x = -9469; y = 40; radius = 1.5; fix = 'Only a new start of the world puts the character back against the wall.' }
    Seconds = 130
    Patience = 30
    Casts = $false
    Company = $true
    Helpers = @{ F2 = '/say .companion summon Nurse'; F3 = '/say .companion dismiss Nurse'; F9 = '/target Nurse' }
    Watch = @{ log = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'wall'; cond = 'unit'; who = 'target'; unit = 'Nurse'; seconds = 10; setup = 'Nurse cannot be selected' } }
        @{ Keys = @('2'); Every = 4500; Observe = @{ name = 'wall heal'; cond = 'log'; kind = 'SPELL_HEAL'; by = 'by=Cornered'; to = 'to=Nurse'; seconds = 14 } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'dismiss'; cond = 'chat'; text = 'Companion dismissed'; seconds = 15; setup = 'Nurse was not sent away' } }
        @{ Route = , @(-9468, 56); Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon2'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'Nurse was not summoned on the square' } }
        @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'open'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('2'); Every = 4500; Observe = @{ name = 'open heal'; cond = 'log'; kind = 'SPELL_HEAL'; by = 'by=Cornered'; to = 'to=Nurse'; seconds = 14 } }
    )
    NotProven = 'That she stands behind the character and to the side; see the pictures', 'A doorway, a fence, and a companion that is summoned while the character walks'
    Judge = {
        foreach ($place in @('wall heal', 'against the wall'), @('open heal', 'on the square')) {
            $heal = Step $place[0]
            if (!$heal) { continue }
            $blind = First @(Lines 'error' | Where-Object { $_.At -ge $heal.From -and $_.At -le $heal.To -and $_.Text -match 'line of sight' })
            $other = Last @(Lines 'error' | Where-Object { $_.At -ge $heal.From -and $_.At -le $heal.To })
            Check "Nothing stands between the two $($place[1])" $(if ($heal.Met) { $true } elseif ($blind) { $false }) $(if ($heal.Met) { 'Holy Light reaches her' } else { "$($other.Text)" })
        }
        $open = Step 'open'
        if ($open) {
            $last = Last @(Company 'open' | Where-Object { $_.Who['Nurse'] })
            $away = if ($last) { $last.Who['Nurse'].Away }
            Check 'On the square she is beside the character, not on the same spot' $(if ($last) { $away -ge 0.5 -and $away -le 2.5 }) $(if ($last) { "$away yards" } else { 'no place of her' })
        }
    }
}
