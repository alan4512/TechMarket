# Source of the user guide

This folder contains everything that is needed to change and rebuild [TechMarket_User_Guide.pdf](../TechMarket_User_Guide.pdf).

| File | Content |
|---|---|
| `user-guide.html` | Text and layout of the guide; each page is one `<section class="page">` |
| `images/` | The pictures used in the guide |
| `build-guide.ps1` | Checks the layout and prints the PDF |

## Rebuild the PDF

You need Windows and Google Chrome. Run in PowerShell in the project folder:

```powershell
powershell -ExecutionPolicy Bypass -File docs\guide-src\build-guide.ps1
```

If Chrome is not in its usual folder, add `-Chrome <path of chrome.exe>`.

The script stops and keeps the existing PDF if text is cut off, a picture is missing, or the number of pages is wrong. Git reports the PDF as changed after every build, even if it looks the same, because Chrome stores the time of printing in it.

## Change the guide

- Open `user-guide.html` in a text editor to change it, and in Chrome to look at it.
- A page has a fixed size (A4). If the text no longer fits, shorten it or move part of it to another page.
- After adding or removing a page, correct the "Page … of 10" lines and the table of contents by hand. The guide must have 5 to 10 pages.
- To replace a picture, save the new one under the same name in `images/`. Use only real screens of TechMarket with invented data, taken with a separate test database (see "With a separate test database" in the [project README](../../README.md)).
