p = 'app/src/main/java/com/arsdportal/ui/profile/SettingsScreen.kt'
s = open(p).read()
old_sig = '''    onSetBiometricLock: (Boolean) -> Unit,'''
new_sig = '''    onSetBiometricLock: (Boolean) -> Unit,
    // A security setting change is confirmed by the device credential first, so the switch cannot
    // be turned on or off by whoever happens to be holding an unlocked phone.
    onConfirmSecurityChange: (((() -> Unit) -> Unit))? = null,'''
assert old_sig in s, 'settings signature'
s = s.replace(old_sig, new_sig, 1)

old_row = '''                enabled = state.biometricAvailable,
                onCheckedChange = onSetBiometricLock'''
new_row = '''                enabled = state.biometricAvailable,
                onCheckedChange = { enable ->
                    val apply = { onSetBiometricLock(enable) }
                    val confirm = onConfirmSecurityChange
                    if (confirm != null) confirm(apply) else apply()
                }'''
assert old_row in s, 'device lock row'
s = s.replace(old_row, new_row, 1)
open(p, 'w').write(s)
print('settings row confirms first')

p = 'app/src/main/java/com/arsdportal/ui/navigation/AppScaffold.kt'
s = open(p).read()
old = '''    onSetBiometricLock: (Boolean) -> Unit,'''
new = '''    onSetBiometricLock: (Boolean) -> Unit,
    onConfirmSecurityChange: (((() -> Unit) -> Unit))? = null,'''
assert old in s
s = s.replace(old, new, 1)
old = '''                    onSetBiometricLock = onSetBiometricLock,'''
new = '''                    onSetBiometricLock = onSetBiometricLock,
                    onConfirmSecurityChange = onConfirmSecurityChange,'''
assert old in s
s = s.replace(old, new, 1)
open(p, 'w').write(s)
print('scaffold passes it through')

p = 'app/src/main/java/com/arsdportal/MainActivity.kt'
s = open(p).read()
old = '''                    onSetBiometricLock = vm::setBiometricLock,'''
new = '''                    onSetBiometricLock = vm::setBiometricLock,
                    // The switch only moves after the student has proved it is their device.
                    onConfirmSecurityChange = { action ->
                        pendingBiometricAction = action
                        promptAuthentication()
                    },'''
assert old in s, 'main activity wiring'
s = s.replace(old, new, 1)
open(p, 'w').write(s)
print('main activity prompts')
