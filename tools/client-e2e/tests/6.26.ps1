# 6.26 Pummel of the Knuckleduster stops Fireball; every fire spell waits 5 seconds and Frostbolt still works.
@{
    Account = 'tester4'; Character = 'Kicked'; NeedsCommit = 'f9afd9f6'
    Seconds = 200
    Patience = 30
    Helpers = @{ F9 = '/targetenemy'; F6 = '/cast Fireball' }
    Watch = @{ log = $true; cast = $true; bar = $true; own = $true; kick = 'Pummel'; kickBy = 'SPELL_DAMAGE'; cooldowns = @(1, 2)
        school = @('Fireball', 'Fire Blast', 'Scorch', 'Flamestrike'); enemy = 'Defias Knuckleduster' }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Knuckleduster'; full = 90; range = 1; seconds = 40; clear = 'F9'; setup = 'no Knuckleduster' } }
        # Pummel comes 2 seconds after the first blow and then every 7 to 15. Fireball rank 1 takes 1.5 seconds and hurts little.
        @{ Keys = @('1'); Every = 1900; Observe = @{ name = 'kicked'; cond = 'kicked'; seconds = 70; setup = 'no Pummel during a cast within 70 s' } }
        # Not in the global cooldown of the Fireball: that refuses too.
        @{ Keys = @('1'); Every = 350; Observe = @{ name = 'refused'; cond = 'refused'; text = 'not ready yet'; later = 1.6; seconds = 2.8 } }
        @{ Keys = @('2'); Every = 350; Observe = @{ name = 'frost'; cond = 'started'; spell = 'Frostbolt'; seconds = 4 } }
        @{ Keys = @('1'); Every = 500; Observe = @{ name = 'fire again'; cond = 'started'; spell = 'Fireball'; seconds = 12 } }
        # Not judged: the highest rank ends the fight.
        @{ Keys = @('F6'); Every = 1200; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 45 } }
    )
    NotProven = 'The dark clock on the buttons: the test reads its length from the client', 'Other schools than fire; an interrupt of Frostbolt locks frost'
    Problem = { OtherAttacker 'Defias Knuckleduster' }
    Judge = {
        $kick = First (Lines 'kick' 'casting=1')
        if (!$kick) { Check 'Pummel stops Fireball' $null 'no Pummel during a cast'; return }
        $at = $kick.At
        $around = { param($line) $line.At -ge $at - 0.4 -and $line.At -le $at + 0.7 }
        $stopped = First @(Lines 'cast' 'interrupted;spell=Fireball' | Where-Object { & $around $_ })
        Check 'Pummel stops Fireball' ([bool] $stopped) $(if ($stopped) { '{0:0.0} s after Pummel' -f ($stopped.At - $at) } else { 'the cast went on' })
        Check 'Interrupted appears on the screen' ([bool] @(Lines 'error' | Where-Object { $_.Text -eq 'Interrupted' -and (& $around $_) }).Count) ((Lines 'error' | Where-Object { & $around $_ } | ForEach-Object Text) -join ', ')
        $fire = Last @(Lines 'cooldown1' | Where-Object { $_.At -ge $at - 0.4 -and $_.At -le $at + 1 })
        Check 'Fireball waits 5 seconds' ([bool] ($fire -and $fire.F.tenths -ge 45 -and $fire.F.tenths -le 55)) $(if ($fire) { "$($fire.F.tenths / 10) s" } else { 'no wait' })
        $school = Last @(Lines 'school' | Where-Object { $_.At -ge $at - 0.4 -and $_.At -le $at + 1 })
        Check 'Every fire spell waits' ([bool] ($school -and $school.F.waiting -and !$school.F.idle)) $(if ($school) { $school.Text } else { 'nothing changed' })
        $frost = @(Lines 'cooldown2' | Where-Object { $_.At -ge $at - 0.4 -and $_.At -le $at + 4 } | ForEach-Object { $_.F.tenths })
        Check 'Frostbolt does not wait' (!@($frost | Where-Object { $_ -gt 16 }).Count) "longest $(($frost + 0 | Measure-Object -Maximum).Maximum / 10) s"
        $early = First @(Lines 'cast' 'start;spell=Fireball' | Where-Object { $_.At -gt $at + 0.3 -and $_.At -lt $at + 4.7 })
        $no = First @(Lines 'error' 'not ready yet' | Where-Object { $_.At -ge $at + 1.5 -and $_.At -le $at + 5 })
        Check 'Fireball is refused meanwhile' $(if ($early) { $false } elseif ($no) { $true }) $(if ($early) { 'cast {0:0.0} s after Pummel' -f ($early.At - $at) } elseif ($no) { $no.Text } else { 'no key press in that time' })
        $begun = First (Lines 'step' 'frost')
        $cast = First @(Lines 'cast' 'start;spell=Frostbolt' | Where-Object { $_.At -gt $at -and $_.At -le $at + 5 })
        $denied = @(Lines 'error' 'not ready yet' | Where-Object { $begun -and $_.At -gt $begun.At + 0.5 -and $_.At -lt $at + 4.8 }).Count
        Check 'Frostbolt works meanwhile' $(if ($cast) { $true } elseif ($denied) { $false }) $(if ($cast) { 'cast {0:0.0} s after Pummel' -f ($cast.At - $at) } else { "$denied refusals" })
        $again = First @(Lines 'cast' 'start;spell=Fireball' | Where-Object At -ge ($at + 4.7))
        Check 'Fireball works again afterwards' $(if ($again) { $true } elseif ($timeouts -contains 'fire again') { $false }) $(if ($again) { '{0:0.0} s after Pummel' -f ($again.At - $at) } else { 'not seen' })
    }
}
