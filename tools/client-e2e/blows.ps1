# The blows that the server told the client about, to compare with the combat log of the client (6.1b).
# The world keeps the last 64 packets of a player, without a time. What an older look and this one share is what both have:
# the end of the old one is the begin of the new one.
function NewPackets([string[]] $old, [string[]] $now) {
    for ($same = [math]::Min($old.Count, $now.Count); $same -gt 0; $same--) {
        $match = $true
        for ($i = 0; $i -lt $same; $i++) { if ($old[$old.Count - $same + $i] -ne $now[$i]) { $match = $false; break } }
        if ($match) { break }
    }
    if ($same -lt $now.Count) { $now[$same..($now.Count - 1)] }
}
# The same, but it says so when the looks share nothing: then packets in between were lost, and none can be called absent.
function JoinPackets([string[]] $old, [string[]] $now) {
    $new = @(NewPackets $old $now)
    if ($old.Count -and $new.Count -eq $now.Count -and $now.Count) { '(gap)' }
    $new
}
