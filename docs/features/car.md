---
paths:
  - "apps/ios/iosApp/CarPlaySceneDelegate.swift"
  - "shared/ui/src/androidMain/kotlin/listening/RecitationMedia.android.kt"
---

# In the car

Android Auto and CarPlay list the surahs, the reciters and «المنزّلة», which holds only recitations downloaded whole.
A surah plays in the current voice, a reciter takes over the current surah. Selected recitations are not listed there;
one begun on the phone goes on in the car.

- The car says why a voice failed. Only CarPlay can tell a missing connection from a recording that did not load, and
  offers another try.
- Android Auto takes a spoken surah or reciter; words that name neither change nothing. Said to the phone's Assistant,
  the request opens the listening mode.
- **Testing Android Auto:** any install, on a phone with the Desktop Head Unit or on an Android Automotive emulator.
- **Testing CarPlay:** a build signed by the app's team, which has the entitlement. Xcode 27's Simulator has no
  CarPlay: use a car, or an iPhone on USB with Siri on and Device Hub › Device › CarPlay Simulator.
