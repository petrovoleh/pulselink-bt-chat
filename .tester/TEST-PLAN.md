# Test Plan: PulseLink (`com.pulselink.btchat`) Full App Audit

**Branch:** `test/full-app-audit`  
**Test Location:** `app/src/test/java/com/pulsegram/btchat/` (JVM unit + Robolectric) & `app/src/androidTest/java/com/pulsegram/btchat/` (Compose UI / Instrumented)  
**Test Framework:** JUnit 4 + `kotlinx-coroutines-test` + Robolectric + Jetpack Compose UI Test (`ui-test-junit4`)

---

## Test Suites

### 1. `app/src/test/java/com/pulsegram/btchat/bluetooth/PulsePacketCodecTest.kt`
- **Suite:** `PulsePacketCodec` binary framing, chunking, ACK/SACK, Beacon, KeyExchange, and TTL relay.
- **Mocking Strategy:** None (pure JVM unit tests; `ParcelUuid` / `UUID` covered under Robolectric if needed or pure methods).
- **Test Cases:**
  1. `encodeAndDecodeSingleChunkChatMessage` (`unit`): Short ASCII and UTF-8 Ukrainian text round-trips accurately on Extended PHY.
  2. `encodeAndDecodeMultiChunkLegacy1M` (`unit`): Long text splits into multiple Legacy 1M frames (`<= 23` bytes each) and reassembles cleanly.
  3. `encodeEmptyMessageProducesSingleEmptyChunk` (`edge-case`): Empty message produces 1 frame with empty payload.
  4. `encodeLargePayloadExceeding250ChunksOnLegacy` (`edge-case`): Verifies behavior when payload exceeds `maxChunkBytes * 250` on Legacy 1M (exposes potential truncation bug if >3000 bytes).
  5. `encodeAndDecodeFullAckAndSelectiveAck` (`unit`): Full ACK (`0x01`) and Selective-ACK (`0x02` + chunk indices) round-trip correctly.
  6. `encodeAndDecodeBeaconWithAndWithoutL2capPsm` (`unit`): Beacon encodes/decodes nodeId, nickname, coded flags, rollingSeq, and optional L2CAP PSM.
  7. `encodeAndDecodeKeyExchangeWithL2capPsm` (`unit`): 33-byte compressed EC key + 2-byte PSM round-trips and `extractL2capPsm` returns exact PSM.
  8. `decrementTtlForRelay` (`unit` / `edge-case`): TTL decrements from 2 → 1 → 0 and returns `null` when TTL is 0 or frame is invalid.
  9. `decodeInvalidFramesReturnsNull` (`error-handling`): Null, short (`< 11` bytes), and wrong magic byte frames return `null`.
  10. `trimUtf8BytesDoesNotSplitMultibyteEmojiOrCyrillic` (`edge-case`): Long Cyrillic/emoji nicknames trim cleanly at UTF-8 character boundaries.

### 2. `app/src/test/java/com/pulsegram/btchat/crypto/PulseCryptoManagerTest.kt`
- **Suite:** `PulseCryptoManager` ECDH P-256 key generation, SEC1 point compression/decompression, AES-128-GCM encryption/decryption, and `wipeAllKeys`.
- **Mocking Strategy:** Robolectric `ApplicationProvider.getApplicationContext()` for `SharedPreferences` and Android `Base64`.
- **Test Cases:**
  1. `localCompressedPublicKeyIs33BytesWithValidPrefix` (`unit`): Key starts with `0x02` or `0x03` and has length 33.
  2. `ecdhSharedSecretMatchesBetweenTwoPeers` (`integration`): Peer A registers Peer B's compressed key and vice versa; A encrypts, B decrypts to exact plaintext (including Ukrainian & emojis).
  3. `encryptAndDecryptEmptyString` (`edge-case`): Empty string encrypts and decrypts cleanly (verifies `raw.size < GCM_IV_LEN + 12` boundary).
  4. `registerInvalidPeerKeyReturnsFalse` (`error-handling`): Too-short key or invalid prefix (`0x04`) returns `false`.
  5. `decryptWithoutPeerKeyReturnsWaitingMessage` (`error-handling`): Unregistered peer returns waiting message with `isEncrypted = true`.
  6. `decryptCorruptedCiphertextReturnsErrorString` (`error-handling`): Tampered base64/GCM tag fails authentication cleanly without crashing.
  7. `wipeAllKeysClearsPeerKeys` (`unit`): `hasPeerKey` becomes `false` after `wipeAllKeys()`.

### 3. `app/src/test/java/com/pulsegram/btchat/data/PulseDatabaseHelperTest.kt`
- **Suite:** `PulseDatabaseHelper` SQLite persistence, welcome message seeding, CRUD, peer upsert, and config preferences.
- **Mocking Strategy:** Robolectric `ApplicationProvider.getApplicationContext()` with in-memory/temp SQLite DB.
- **Test Cases:**
  1. `initialDatabaseContainsWelcomeMessage` (`unit`): Fresh DB has `system_welcome_0` in `BROADCAST_NODE_ID` conversation.
  2. `upsertAndLoadMessageRoundTrip` (`unit`): Text, photo, RSSI (null & non-null), hopCount, retryCount, and `isEncrypted` persist accurately.
  3. `updateMessageStatusAndRetryCount` (`unit`): Status transitions (`QUEUED` → `DELIVERED_ACK`) update DB row.
  4. `deleteMessageAndClearConversation` (`unit`): Single message and full conversation deletion leave other conversations intact.
  5. `wipeAllDataResetsAndReSeedsWelcome` (`unit`): Wipes all messages & peers and re-inserts welcome message.
  6. `upsertAndLoadPeersOrderedByLastSeen` (`unit`): Peers persist and load sorted by `last_seen_ts DESC`.
  7. `saveAndLoadRadioConfig` (`unit`): All `RadioConfig` fields round-trip via `SharedPreferences`.

### 4. `app/src/test/java/com/pulsegram/btchat/util/UltraImageCompressorTest.kt`
- **Suite:** `UltraImageCompressor` WebP compression, Zlib deflate/inflate, `IMG1:`/`IMGB:` payload detection & decoding.
- **Mocking Strategy:** Robolectric `Bitmap` & `Base64`.
- **Test Cases:**
  1. `isPhotoPayloadDetectsImg1AndImgbWithLeadingWhitespace` (`edge-case`): Checks `IMG1:`, `img1:`, `IMGB:`, and leading whitespace.
  2. `compressBitmapAndDecodeBackPreservesAspectRatio` (`unit`): 1600x800 bitmap compresses under `HIGH_BITRATE_1M_MAX_BYTES` and decodes back to `<= 800px` with 2:1 aspect ratio.
  3. `decodeInvalidOrEmptyPayloadReturnsNull` (`error-handling`): `IMG1:` empty or garbage returns `null` without throwing.
  4. `decodeImgbWithLeadingWhitespace` (`edge-case`): Verifies `IMGB:` payload with leading whitespace decodes or handles trimming consistently.

### 5. `app/src/test/java/com/pulsegram/btchat/model/PulseModelsTest.kt`
- **Suite:** `PulseModels` (`BtPhyMode`, `DetectedPhy`, `NearbyPeer`, `ChatMessage`, `PulseSticker`).
- **Mocking Strategy:** None (pure JVM unit tests).
- **Test Cases:**
  1. `nearbyPeerSignalStrengthBarsAndDistanceEstimation` (`unit`): Verifies 1..4 bars thresholds and positive distance calculation across RSSI bounds.
  2. `chatMessageParsedLocationAndStickerAndSos` (`unit`): Verifies `LOC:50.4501,30.5234`, `STK:RADAR_PING`, `SOS:Help`, and `previewText`.
  3. `pulseStickerWirePayloadRoundTrip` (`unit`): Every `PulseSticker` entry round-trips via `fromCode`.

### 6. `app/src/test/java/com/pulsegram/btchat/ui/PulseViewModelTest.kt`
- **Suite:** `PulseViewModel` conversation list aggregation, `openConversation`/`closeConversation`, location formatting, and `panicWipeAll`.
- **Mocking Strategy:** Robolectric `Application` + `MainDispatcherRule` (`StandardTestDispatcher`).
- **Test Cases:**
  1. `conversationsPinsGlobalMeshAtTop` (`unit`): Global mesh conversation (`0xFFFF`) is always first in `conversations`.
  2. `openAndCloseConversationUpdatesSelectedId` (`unit`): `selectedConversationId` updates on open/close.
  3. `sendLocationAndSosFormatsExpectedStrings` (`unit`): Verifies `LOC:` and `SOS:` formatting.

### 7. `app/src/androidTest/java/com/pulsegram/btchat/ui/PulsegramScreensTest.kt`
- **Suite:** Jetpack Compose UI tests for main navigation tabs (`Чати`, `Радар`, `Налаштування`), settings toggles, and AdMob banner container on the last tab (`Налаштування`).
- **Mocking Strategy:** `createAndroidComposeRule<MainActivity>()` or `createComposeRule()`.
- **Test Cases:**
  1. `bottomNavigationSwitchesBetweenThreeTabs` (`integration`): Tapping Chats, Radar, and Settings tabs displays respective screen content.
  2. `settingsTabDisplaysProfileModesAndAdBanner` (`integration`): Verifies Settings tab shows profile card, power presets, Panic Wipe button, and AdMob banner slot.

---

## Coverage Goals
- **Covered:** All 7 core application modules (`PulsePacketCodec`, `PulseCryptoManager`, `PulseDatabaseHelper`, `UltraImageCompressor`, `PulseModels`, `PulseViewModel`, `PulsegramScreens`).
- **Intentionally Excluded:** Live hardware BLE GATT/L2CAP/Extended Advertising callbacks in `PulseRadioEngine` that require two physical Bluetooth 5.0 radios (covered by manual/device testing; pure logic helpers extracted or tested via unit tests).
- **Estimated Test Count:** ~38 unit/integration tests + 2 Compose UI tests (~40 total).
