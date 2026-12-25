import io

p = 'app/src/main/java/app/nodes/ui/screens/player/NowPlayingScreen.kt'
s = io.open(p, encoding='utf-8').read()

# Reference measurements (from the first reference image):
# - Left/right circles: 43.4dp diameter
# - Capsule: 138.5dp width
# - All action row height: 44.4dp

# Adjust circles from 44dp to 43dp, capsule from 180dp to 139dp
count = 0

# Circle sizes in ControlsActionRow
old1 = '''        Box(
            modifier = Modifier
                .liquidGlassTouch(lyricsTouch)
                .size(44.dp)
                .liquidGlass('''
new1 = '''        Box(
            modifier = Modifier
                .liquidGlassTouch(lyricsTouch)
                .size(43.dp)
                .liquidGlass('''
if old1 in s:
    s = s.replace(old1, new1, 1)
    count += 1

# Capsule dimensions
old2 = '''                .liquidGlassTouch(capsuleTouch)
                .width(180.dp)
                .height(44.dp)
                .liquidGlass('''
new2 = '''                .liquidGlassTouch(capsuleTouch)
                .width(139.dp)
                .height(43.dp)
                .liquidGlass('''
if old2 in s:
    s = s.replace(old2, new2)
    count += 1

# Icon size in circles
old3 = '''            Icon(
                imageVector = Icons.Rounded.FormatQuote,
                contentDescription = null,
                tint = SpartialWhite,
                modifier = Modifier.size(20.dp),
            )'''
new3 = '''            Icon(
                imageVector = Icons.Rounded.FormatQuote,
                contentDescription = null,
                tint = SpartialWhite,
                modifier = Modifier.size(19.dp),
            )'''
if old3 in s:
    s = s.replace(old3, new3)
    count += 1

# Queue icon size
old4 = '''            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                contentDescription = null,
                tint = SpartialWhite,
                modifier = Modifier.size(22.dp),
            )'''
new4 = '''            Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                contentDescription = null,
                tint = SpartialWhite,
                modifier = Modifier.size(21.dp),
            )'''
if old4 in s:
    s = s.replace(old4, new4)
    count += 1

# DockAction circle size
old5 = '''private fun DockAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)'''
new5 = '''private fun DockAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(43.dp)
            .clip(CircleShape)'''
if old5 in s:
    s = s.replace(old5, new5)
    count += 1

# DockAction icon sizes inside capsule - reference shows them at ~19-20dp
old6 = '''            modifier = Modifier.size(20.dp),'''
new6 = '''            modifier = Modifier.size(19.dp),'''
# This appears in DockAction function only - count matches
matches = s.count(old6)
if matches >= 1:
    # Replace only in DockAction context
    idx = s.find('private fun DockAction(')
    if idx > 0:
        end = s.find('\n@Composable', idx)
        if end < 0: end = len(s)
        segment = s[idx:end]
        segment = segment.replace(old6, new6)
        s = s[:idx] + segment + s[end:]
        count += matches

io.open(p, 'w', encoding='utf-8', newline='\n').write(s)
print(f'Applied {count} size adjustments to match reference dimensions')
