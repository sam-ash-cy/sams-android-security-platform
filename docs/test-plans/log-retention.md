# Test plan: Log retention, clearing and pages

Branch `feat/platform-coverage`. ADR 0018 (Update log retention), ADR 0010 (M6 review follow-up).

## Automated

```
./gradlew :shared:store:jvmTest :shared:core:jvmTest :android:app:testDefaultDebugUnitTest
```

| Test | Covers |
|---|---|
| `LogRetentionTest.appLogDropsOldEntriesThenKeepsTheNewestUpToTheCap` | age then count |
| `LogRetentionTest.oldPendingChangesSurvivePruningSoUndoStillWorks` | `pending()` is identical before and after pruning; closed old changes and old restore points go |
| `LogRetentionTest.countCapKeepsTheNewestPlusPending` | cap keeps the newest plus pinned pending |
| `LogRetentionTest.clearKeepsOnlyWhatCanStillBeUndone` | clear keeps pending, drops restore points |
| `LogRetentionTest.fileStoresKeepPrunedAndClearedStateAcrossRestarts` | files rewritten atomically and reloaded |
| `PagingTest` (2) | 50 per page, clamped index, empty list |
| `ProfilesTest.badFilesAreRefusedWhole` | more than 50 settings refuses the file |

## Manual (Galaxy S24 FE)

1. **Retention.** Settings, Data shows "Keep logs for 90 days" selected. Apply and undo a few controls. Set the phone date 100 days ahead, restart the app: closed changes are gone from the Audit log, but a change still applied shows "Undo this change" and Undo works.
2. **Clear app log.** With problems in the App log, Data, "Clear app log", Clear: the App log says "No problems" and the banner is gone.
3. **Clear audit log.** With a restore point, one applied change and one undone change: "Clear audit log" (with the lock on, asks for your fingerprint). Afterwards only the applied change is listed, Undo all still works, the restore point is gone.
4. **Pages.** With over 50 audit entries: "Page 1 of 2", Newer disabled; Older shows the earlier entries. TalkBack reads the page position.
5. **Import fixes.** Import profile A, open its preview, go to Settings and import B: a new preview opens with B's controls; going back to A's preview shows "Bundle not found". The import dialog lists each app setting with On/Off or its value. A profile with an invalid entry: the App log lists "Some profile entries were left out".
