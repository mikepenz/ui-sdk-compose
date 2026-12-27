---
title: File Input
description: Validate, hold and list chosen files, with a trigger, a dropzone and a removable file list. The platform picker is yours.
section: components
group: Forms
order: 32
react: https://ui-sdk.dev/docs/react/components/file-input
---

# File Input

Use a File Input for uploads and attachments. It holds the chosen files, validates them (type, size, your own rules, a maximum count), reports rejections, and offers a trigger, a dropzone state and a
keyboard-navigable list with remove buttons. Compose has no common file type or file picker, so **the platform is plugged in**: provide a `FilePlatform` (each target ships one, see [Platforms](#platforms)), or open your native picker in `onRequestFiles`,
hand the result back with `FileInputApi.addFiles`, and forward platform drag/drop/paste events to `drag`, `drop` and `paste`. Files are described by a `FileEntry` (name, size, MIME type, ...) that
carries your platform object in `handle`.

## Installation

```kts
// build.gradle.kts, commonMain.dependencies
implementation("com.mikepenz.uisdk:ui-sdk-components:0.5.1")
```

```kotlin
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.fileinput.FileInputApi
import com.mikepenz.uisdk.components.fileinput.rememberFileInputController
```

## Platforms

```kotlin
CompositionLocalProvider(LocalFilePlatform provides rememberFilePlatform()) { App() }
```

| Target | `rememberFilePlatform()` | Picker | Drop | Paste | `FileEntry.handle` |
|---|---|---|---|---|---|
| Desktop | `DesktopFilePlatform` | AWT dialog, Swing folder chooser | files and folders | copied files | `java.io.File` |
| Android | `AndroidFilePlatform(context)` | system document picker | content from other apps | content on the clipboard | `android.net.Uri` |
| iOS | `IosFilePlatform()` | document picker (Files) | files from other apps | files and images | `NSURL` |
| Web | `WebFilePlatform()` | `<input type="file">` | files and folders | the browser's `paste` event | JS `File` |

- `capture` reaches the browser only. For the camera on Android or iOS, or the iOS photo library, open your own picker in `onRequestFiles` and pass the result to `addFiles`.
- Android: the library's manifest declares the invisible activity that hosts the picker, so your activity needs no wiring. Drops from other apps need a context that is, or wraps, an activity. A drag shows as dragging before its content is known, dragged text included. If the system recreates your activity or ends the process while the picker is open, the pick is lost.
- iOS: picked, dropped and pasted files are copies in the temporary directory; a picked folder stays in place with its security scope open. Text and links are left to text fields.
- Web and iOS load dropped and pasted files after the event, so they arrive a moment later.

To write your own, implement `FilePlatform`. Where reading is asynchronous, override `readDrop` and `readClipboard`, which hand the files to a callback.

## Composition

```text
FileInput                          FileInput(value, onValueChange, onRequestFiles, accept, ...) { info -> ... }   slot file-input
├── FileInputTrigger               FileInputScope.FileInputTrigger { }                                             slot file-input-trigger
├── FileInputDropzone              FileInputScope.FileInputDropzone { zone -> }                                    slot file-input-dropzone
└── FileInputList                  FileInputScope.FileInputList { files -> }                                       slot file-input-list
    └── FileInputItem              FileInputListScope.FileInputItem(file, index) { item -> }                       slot file-input-item
        └── FileInputItemRemove    FileInputItemScope.FileInputItemRemove { }                                      slot file-input-item-remove
```

`FileInput` validates and stores the files. The trigger asks the host for files, the dropzone shows the drag state, the list renders each file. The root is a `Box`: stack the parts with a `Column`.

## Usage

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#file-input-basic"
```

The trigger (click, Enter or Space) calls `onRequestFiles(FileRequest(accept, multiple, directory, capture))` and does nothing else. Here the host's `picker` answers synchronously; in a real app open
the platform dialog and call `addFiles` when it returns. `addFiles` validates, merges (`multiple`) or replaces (single), calls `onValueChange` (reason `Imperative`; pass `reason = FileInputReason.Picker` for picked files) and returns the rejections.

### Limits and validation

Files are checked in this order: `accept` (MIME types, `type/*` wildcards, `.extensions`), `minSize`/`maxSize` (bytes), your `validate` (its strings become `FileRejectionReason.Custom`), then `maxFiles`
(the first files that passed everything else are kept; the rest get `TooManyFiles`). `onReject` receives every rejected file with all the reasons it failed, after `onValueChange`, even when nothing was accepted.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#file-input-validation"
```

### Dropzone

With a `LocalFilePlatform` the dropzone takes drops and Ctrl/Cmd+V pastes itself. Without one it only holds state: when the host sees a drag over it, call `drag(files)` (and `drag(null)` when it ends); `FileInputDropzoneState` then says whether the dragged files would be
accepted (`dragAccept`) or not (`dragReject`: none accepted, e.g. wrong type or too many). On drop call `drop(files)`, on paste `paste(files)`.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#file-input-dropzone"
```

Keep a trigger next to a dropzone for keyboard and screen reader users.

### Controlled and single file

Pass `value` to control the files. Without `multiple` a new file replaces the current one (`maxFiles` does not apply). Ignore a change by not storing it.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsForms2Test.kt#file-input-controlled"
```

`directory = true` lets the host pick a folder (it implies `multiple`; set `FileEntry.path` to the path relative to the folder). `capture` is forwarded in `FileRequest` for camera pickers. `disabled` (also from a surrounding `Field`)
blocks everything, `required` is exposed in `FileInputState` only.

### Platform picker, window drop and paste

`Modifier.fileDropTarget(controller)` takes drops on any element (the window root for ui-sdk's `target="document"`), `Modifier.filePasteTarget(controller)` file pastes from one (ui-sdk `pasteTarget`), and `FileInputTrigger(controller)` can sit outside the root.

```kotlin src="sample/src/jvmTest/kotlin/com/mikepenz/uisdk/sample/docs/SnippetsP3Test.kt#p3-file-platform"
```

## Own elements

Every part takes `render`, which draws its element with your own composable: put the given `modifier` on exactly one element and call `content` inside it (`PartRender<S>`, where `S` is the state the part's `content` gets). That element is then this part of this instance: slot, role, state, keys, press and focus come with the `modifier`, so give it no click or focus of its own. The part's `modifier` parameter, and marks in it such as `agentSecret()`, stay on a node around your element. A part of your own is a composable on the part's scope, which has the controller API as `api`. See [Build your own component](/guides/build-your-own-component).

## Styling

| Slot | Part | What to read |
|---|---|---|
| `file-input` | root | `FileInputState` |
| `file-input-trigger` | `FileInputTrigger` | `FileInputState` |
| `file-input-dropzone` | `FileInputDropzone` | `FileInputDropzoneState` |
| `file-input-list` | `FileInputList` | the `List<FileEntry>` |
| `file-input-item` | `FileInputItem` | `FileInputItemState` |
| `file-input-item-remove` | `FileInputItemRemove` | `FileInputItemRemoveState` |

| State class | Fields |
|---|---|
| `FileInputState` | `value: List<FileEntry>`, `disabled`, `required`, `dragging` |
| `FileInputDropzoneState` | `dragging`, `dragAccept`, `dragReject`, `disabled` |
| `FileInputItemState` | `file: FileEntry`, `index: Int`, `disabled`, `interaction: InteractionState` |
| `FileInputItemRemoveState` | `file: FileEntry`, `disabled`, `interaction: InteractionState` |

## API Reference

### FileInput

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Applied to the root (slot `file-input`). |
| `value` | `List<FileEntry>?` | `null` | Controls the files. |
| `defaultValue` | `List<FileEntry>` | `emptyList()` | Initial files. |
| `onValueChange` | `((List<FileEntry>, FileInputChangeDetails) -> Unit)?` | `null` | Called first; `cancel()` refuses the change. `details.change` (`FileInputChange`): `added`, `removed`, `rejected`. |
| `onReject` | `((List<FileRejection>, ChangeDetails<FileInputReason>) -> Unit)?` | `null` | Rejected files of one batch. |
| `onRequestFiles` | `((FileRequest) -> Unit)?` | `null` | The trigger / `open()` asks the host to show its picker. |
| `accept` | `String` | `""` | Comma separated MIME types, `type/*`, `.ext`; empty accepts all. |
| `multiple` | `Boolean` | `false` | Keep several files; otherwise a new file replaces the old. |
| `directory` | `Boolean` | `false` | Folder pick; implies `multiple`. |
| `capture` | `FileCapture?` | `null` | `Environment`, `User`, `Any`; forwarded in `FileRequest`. |
| `maxFiles` | `Int?` | `null` | Total files held (multiple only). |
| `minSize` / `maxSize` | `Long?` | `null` | Byte limits. |
| `validate` | `((file: FileEntry, accepted: List<FileEntry>) -> List<String>)?` | `null` | Your reasons; empty list accepts. `accepted` = files of this batch already accepted. |
| `disabled` | `Boolean` | `false` | No picker, drops, pastes or removal. |
| `required` | `Boolean` | `false` | Exposed in the state only. |
| `invalid` | `Boolean` | `false` | Shows the control as invalid; a surrounding `Field(invalid = true)` does too. In the state. |
| `name` | `String?` | `null` | Name the value is submitted under in a [Form](/guides/forms) (else the `Field`'s name). |
| `announcement` | `((FileInputChange) -> String?)?` | `fileInputAnnouncement` | Spoken through `LocalAnnouncer` after a change; `null` for silence. |
| `controller` | `Controller<FileInputApi>?` | `null` | From `rememberFileInputController()` (may also be used by code outside the root). |
| `content` | `@Composable FileInputScope.(FileInputState) -> Unit` | required | The parts. |

### Parts

| Part | Parameters |
|---|---|
| `FileInputTrigger` | `modifier`, `content: @Composable (FileInputState) -> Unit` (role button; Enter/Space/click) |
| `FileInputDropzone` | `modifier`, `content: @Composable (FileInputDropzoneState) -> Unit` |
| `FileInputList` | `modifier`, `content: @Composable FileInputListScope.(List<FileEntry>) -> Unit` (exposes `collectionInfo`) |
| `FileInputItem` | `file: FileEntry`, `index: Int`, `modifier`, `content: @Composable FileInputItemScope.(FileInputItemState) -> Unit` (content description `"name, 2 KB"`) |
| `FileInputItemRemove` | `modifier`, `content: @Composable (FileInputItemRemoveState) -> Unit` (role button, `"Remove <name>"`, not in the tab order) |

### FileInputApi

| Method | Description |
|---|---|
| `value: List<FileEntry>` | The files. |
| `open(): Boolean` | Calls `onRequestFiles`; `false` when disabled or no handler. |
| `addFiles(files, reason = Imperative): List<FileRejection>` | Validate and add (or replace); returns the rejections. |
| `drop(files)`, `paste(files)` | Same with reasons `Drop` / `Paste`. |
| `focus()`, `isDragging` | Focuses the trigger; whether files are over a dropzone. |
| `drag(files: List<FileEntry>?)` | Start/update (`null` ends) the drag state of the dropzone. |
| `setValue(files): Boolean` | Replace without validation (reason `Imperative`, or the one you pass). |
| `remove(file): Boolean`, `clear(): Boolean` | Remove one / all (reason `Imperative`, or the one you pass). |

### Types and helpers

| Type | Members |
|---|---|
| `FileEntry` | `name`, `size: Long`, `type = ""`, `lastModified = 0`, `path: String? = null`, `handle: Any? = null`, `id` (default `"name:size:lastModified:path"`; equal ids are the same file) |
| `FileRequest` | `accept`, `multiple` (true also for `directory`), `directory`, `capture` |
| `FileInputReason` | `Picker`, `Drop`, `Paste`, `RemovePress`, `Reset`, `Imperative` (`Reset` comes from a form) |
| `FileRejection` | `file`, `reasons: List<FileRejectionReason>` |
| `FileRejectionReason` | `FileType`, `FileTooLarge`, `FileTooSmall`, `TooManyFiles`, `Custom(reason)` |
| `FileCapture` | `Environment`, `User`, `Any` |
| functions | `matchesAccept(file, accept)`, `filterFiles(candidates, accept, minSize, maxSize, validate, capacity)`, `formatFileSize(bytes)` (`512 B`, `1.5 KB`), `relativePath(file)` |

## Accessibility

The trigger is a button (disabled when the input is). The list exposes `collectionInfo` and is one tab stop (roving focus); each item has the content description `"<path or name>, <size>"`;
each remove button is named `"Remove <name>"` (`ScreenReaderStrings.removeFile`, see [words a screen reader hears](/guides/concepts#words-a-screen-reader-hears)), is a button and stays out of the tab order. The dropzone is not a control: the trigger is the focusable element. Changes are announced when an `AnnouncerHost` is above.

### Keyboard

| Key | Effect |
|---|---|
| `Enter` / `Space` on the trigger | Asks the host for files. |
| `Tab` | One tab stop on the file list. |
| Arrow keys, `Home`, `End` | Move between list items. |
| `Delete` / `Backspace` on an item | Remove it and focus the neighbouring item. |

## Differences from ui-sdk React

- Compose has no common picker, drop or clipboard files: a `FilePlatform` supplies them, and you provide it ([Platforms](#platforms)).
- Files are `FileEntry` values, not `File`; `accept` is a string only.
- No `form` attribute; a [Form](/guides/forms) receives the `FileEntry` values.
- No `debug`, no `data-dragging`/`data-drag-accept` attributes (read `FileInputDropzoneState`).
- `validate` returns a `List<String>` (React returns one reason or nothing); `setValue` does not validate, like React.

ui-sdk React reference: https://ui-sdk.dev/docs/react/components/file-input
