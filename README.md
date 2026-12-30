# ShowRun

An Android app for network engineers with Cisco routers. It connects over SSH, saves the config when it really changed, shows what changed, and points out common security mistakes with the commands that fix them.

ShowRun only reads. It never changes a router: you copy the fix and paste it yourself.

![Four ShowRun screens](docs/screens.png)

[**Download the APK**](https://github.com/abdelrahmanzaher74/showrun/releases/latest) (Android 8 or later) · [**Watch the video**](https://abdelrahmanzaher74.github.io/showrun/) (80 seconds)

## Try it without a router

Open the app and choose **Open the demo router**. It holds text read from a real IOS 15.3 router in a lab. Its config has mistakes on purpose, and the next time you press **Read again** they are fixed, so you can see the backups, the changes and the security check without any equipment.

## Features

- **Routers**: model, IOS version, uptime and the state of every port, drawn like the front of the router
- **Backups**: a new one is saved only when the config really changed. Lines that change by themselves, such as the clock period, are ignored
- **Changes**: what was added and removed between two backups, grouped by section, with passwords and keys hidden
- **Security check**: each finding has a level, a place, the reason it matters and the commands to copy
- **Old routers**: many older ones offer only encryption that modern SSH refuses. ShowRun says so, and lets you allow it for one router without lowering it for the others
- **Router identity**: you confirm the router's key the first time. If the key changes later, ShowRun stops before it sends your password

## How it keeps passwords safe

- Passwords and backups are encrypted with a key in the Android Keystore, which never leaves the phone
- Nothing goes to any server. The app has one permission, the network, and talks only to the routers you add
- Android cloud backup and phone-to-phone transfer are turned off for the app
- The list of commands it can send is fixed in [ReadCommand](core/src/main/kotlin/IosShell.kt): `terminal length 0`, `show version`, `show ip interface brief` and `show running-config`. If you give an enable password, it also sends `enable`

## What the security check covers

| Area | Examples |
| --- | --- |
| Passwords | `enable password`, usernames without `secret`, no `service password-encryption` |
| Remote access | Telnet, lines without a login, no access list, SSH version 1, sessions that never close |
| Services | HTTP server, SNMP community `public`, SNMP write access, no log or time server |
| Routing | OSPF without authentication |
| VPN | DES, 3DES, MD5 and small DH groups, also when IOS hides them as defaults |

These are the rules of my Python tool [router-config-audit](https://github.com/abdelrahmanzaher74/router-config-audit), rewritten in Kotlin. The tests compare both on the same configs, finding by finding.

## How it is built

Kotlin, Jetpack Compose, Coroutines and Flow, Room, Hilt, Android Keystore, and JSch for SSH.

| Module | What is in it |
| --- | --- |
| `core` | Plain Kotlin with no Android: reading a config, the rules, the comparison, hiding secrets, talking to the IOS prompt |
| `app` | The screens, the database, encryption and the SSH connection |
| `fakerouter` | A small SSH server that behaves like an old router, for tests |

## Build and test

Open the folder in Android Studio, or:

```bash
./gradlew :app:assembleDebug
./gradlew :core:test :app:testDebugUnitTest
```

To try SSH without a router, start the practice router on your computer, then add your computer's address in the app with port 2222 and the user `admin`:

```bash
./gradlew :fakerouter:run --args="2222 choose-a-password"
```

## Tested on real IOS

The code that the app uses for SSH read two routers running real IOS images in Dynamips, the emulator that GNS3 uses:

| Router | What it offers for key exchange | Modern settings | With old encryption allowed |
| --- | --- | --- | --- |
| 3725, IOS 12.4(15)T14 | `diffie-hellman-group1-sha1` | refused | read |
| 7206VXR, IOS 15.3(3)XB12 | `group-exchange-sha1`, `group14-sha1`, `group1-sha1` | refused | read |

IOS itself is not in this repository, because it belongs to Cisco. Instead, `fakerouter` offers the same old algorithms and answers with text from these routers, so the whole path is tested on every push: a wrong password, a changed key, an enable password, old encryption, and no answer. The tests also run on Android 8 and Android 16 emulators, for the parts that exist only on a phone, such as the Keystore. There, a [script](.github/try-release.py) also installs the shrunken release build, adds an old router and reads it, because shrinking can remove code that the other tests never miss.

## Limits

- Classic IOS only. It was not tried on IOS XE, IOS XR or NX-OS
- It knows the common mistakes in the table, not every possible one. A clean result does not prove that a router is safe
- It signs in with a username and password, not with SSH keys
- It reads when you ask it to. There are no checks in the background yet

## Licences

The app uses the [Barlow](licenses/Barlow-OFL.txt) and [IBM Plex Mono](licenses/IBMPlexMono-OFL.txt) fonts under the SIL Open Font License.

ShowRun is a personal project. It is not made or endorsed by Cisco. Cisco and IOS are trademarks of Cisco Systems, Inc.
