p = 'app/src/main/java/com/arsdportal/ui/profile/AboutScreen.kt'
s = open(p).read()
old = '''        CleanSurfaceCard {
            Text(
                text = "ARSD Campus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )'''
new = '''        CleanSurfaceCard {
            // The mark and the name, drawn rather than pictured, so the name grows with the
            // phone's font size and can be read out.
            BrandLockup()'''
assert old in s, 'about heading'
s = s.replace(old, new, 1)
open(p, 'w').write(s)
print('about card uses the lockup')

# item 9: the sync banner belongs on Home and Settings, not on the tab about his record
p = 'app/src/main/java/com/arsdportal/ui/profile/ProfileScreen.kt'
s = open(p).read()
start = s.index('            if (state.sessionExpired || state.isOffline || !state.syncError.isNullOrBlank() || snap?.partialWarnings?.isNotEmpty() == true) {')
end = s.index('            item {', start)
block = s[start:end]
assert 'PortalStatusBanners' in block, 'banner block'
replacement = ('''            // Sync state lives on Home, where it is about the day, and on Settings, where it is
            // fixed. This tab is about his record, and the fixed line above already says when the
            // information was fetched and whether it is saved.
''')
s = s[:start] + replacement + s[end:]
open(p, 'w').write(s)
print('you tab no longer repeats the banner')
