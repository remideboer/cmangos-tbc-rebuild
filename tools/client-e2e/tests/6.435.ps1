# 6.435 A companion that fights when the Hearthstone is used stops, and travels along.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester25'; Character = 'Bailer'; NeedsCommit = 'ab723313'
    Seconds = 230
    Patience = 40
    Casts = $false # an item: CMSG_USE_ITEM
    Helpers = @{ F2 = '/say .companion summon Porter'; F3 = '/say .companion summon Pathmate'; F4 = '/target Porter'; F5 = '/target Pathmate'; F6 = '/use Hearthstone'; F7 = "/run SendAddonMessage('CompanionBar','Action;1;3;0','WHISPER',UnitName('player'))"; F8 = "/run SendAddonMessage('CompanionBar','Action;1;1;'..(UnitGUID('target') or '0'),'WHISPER',UnitName('player'))"; F9 = "/target $enemy" }
    Watch = @{ cast = $true; chat = $true; inside = $true; near = $true; position = $true; log = $true; ally = 'Porter'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'first'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'Porter was not summoned' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'second'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Pathmate was not summoned' } }
        @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 15; setup = 'no dummy' } }
        @{ Keys = @('F8'); Every = 3000; Observe = @{ name = 'fight'; cond = 'ally'; kind = 'SWING_'; by = 'by=Porter'; seconds = 25; setup = 'Porter did not attack the dummy' } }
    ) + @(& (Join-Path $PSScriptRoot '..\travel-home.ps1'))
    NotProven = 'The faces beside the own window; see the pictures'
    Problem = { if ($timeouts -contains 'home' -and !@(Lines 'cast' 'succeeded;spell=Hearthstone').Count) { 'the stone was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') } }
    Judge = {
        & (& (Join-Path $PSScriptRoot '..\travel-home.ps1') -Checks)
        $there = Step 'home'; $end = Step 'end'
        if (!$there -or !$there.Met -or !$end) { return }
        $blows = @(Lines 'ally' 'SWING_', 'by=Porter')
        Check 'Porter fought until then' $(if (@($blows | Where-Object { $_.At -gt $there.To - 12 -and $_.At -lt $there.To }).Count) { $true }) "$(@($blows | Where-Object { $_.At -lt $there.To }).Count) blows"
        Check 'and does not fight at home' (!@($blows | Where-Object { $_.At -gt $there.To + 1 }).Count) "$(@($blows | Where-Object { $_.At -gt $there.To + 1 }).Count) blows"
        Check 'The character never struck' (!@(Lines 'log' 'by=Bailer').Count) 'no own blow in the log'
    }
}
