# 6.475 No window opens at an NPC that is too far away, hostile or dead (D-82). Grazlix sells to everybody, Brewmaster Drohn is of the
# Horde and stands on the other side of the wall. At the end the shop of Grazlix does open, from nearby. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$enemy = 'Brewmaster Drohn'
@{
    Account = 'tester34'; Character = 'Shunned'; NeedsCommit = '7b4767fb'
    Place = @{ map = 1; x = -979; y = -3688.5; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 210
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Grazlix' @{ F10 = "/target $enemy"; F7 = '/startattack' }
    Watch = @{ chat = $true; windows = $true; deaths = $true; combat = $true; log = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F11'); Every = 1500; Observe = @{ name = 'grazlix'; cond = 'unit'; who = 'target'; unit = 'Grazlix'; seconds = 20; setup = 'Grazlix is not there' } }
        @{ Keys = @('F12'); Every = 2500; Observe = @{ name = 'far'; cond = 'chat'; text = 'No talk: too far away'; seconds = 12 } }
        LookFor 'far-after' 2
        @{ Keys = @('F10'); Every = 1500; Observe = @{ name = 'drohn'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 15; setup = 'Brewmaster Drohn is not there' } }
        @{ Keys = @('F12'); Every = 2500; Observe = @{ name = 'hostile'; cond = 'chat'; text = 'is not friendly'; seconds = 12 } }
        LookFor 'hostile-after' 2
        @{ Keys = @('W:150', 'F7'); Every = 900; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; count = 1; seconds = 50; setup = 'Brewmaster Drohn did not die' } }
        # The corpse may have to be selected again.
        @{ Keys = @('F10', 'F12'); Every = 1500; Observe = @{ name = 'dead'; cond = 'chat'; text = 'it is dead'; seconds = 15; setup = 'the corpse could not be selected' } }
        LookFor 'dead-after' 2
        @{ Route = @(@(-966, -3680), @(-968, -3674), @(-972, -3674.5), @(-980, -3679)); Keys = @('F11'); Every = 1500; Observe = @{ name = 'walk'; cond = 'unit'; who = 'target'; unit = 'Grazlix'; seconds = 45; setup = 'the character did not come to Grazlix' } }
        @{ Keys = @('F12'); Every = 2500; Observe = @{ name = 'near'; cond = 'window'; window = 'merchant'; seconds = 15 } }
        LookFor 'end' 1
    )
    NotProven = $ClickNotTested, 'That the server refuses the packet of a changed client: .tester talk asks the same question first, and NpcAccessTest sends the packets', 'An NPC that fights or is charmed, and a player that is dead or on a flight path'
    Judge = {
        foreach ($part in @(@('far', 'too far away', 'An NPC eight yards away'), @('hostile', 'is not friendly', 'An NPC of the Horde'), @('dead', 'it is dead', 'A dead NPC'))) {
            $ask = Step $part[0]; $after = Step "$($part[0])-after"
            if (!$ask) { continue }
            $until = if ($after) { $after.To } else { $ask.To }
            $open = First @(Lines 'window' | Where-Object { $_.At -ge $ask.From -and $_.At -le $until })
            Check "$($part[2]) opens no window" $(if ($open) { $false } elseif ($ask.Met) { $true }) $(if ($open) { $open.Text } elseif ($ask.Met) { $part[1] } else { 'the chat said nothing of it' })
        }
        $near = Step 'near'
        if ($near) { Check 'From nearby the shop does open' $near.Met $(if ($near.Met) { 'merchant' } else { "$((Last @(Lines 'chat' 'alk: ')).Text)" }) }
    }
}
