# Appendix A acceptance-criteria tracking checklist

Tracks the 96 acceptance-criteria scenarios in Appendix A of
`CHC-KON-Functional-Specification-261202-v3.pdf` against this rebuild's current
state. Per §9.1, "each team delivers... a feature checklist against this
document: each BUILT and TARGET item marked done/partial/not done, with a note
where the team deliberately deviated and why" — this file is that checklist.

Numbering is global (1–96, not restarted per subsection) to match the
`§A.<section> #<n>` style already used in a few code comments (e.g.
`ReceivedInvoiceRepository.kt`'s duplicate-handling comment references `#85`).

**Status key**

- ✅ **Done** — implemented; where a dedicated automated test exists it's cited.
- ⚠️ **Partial** — implemented but with a caveat noted.
- ❌ **Gap** — confirmed missing or wrong during this review; tracked below.
- 🔲 **Device/manual** — inherently needs a real device, printer, screen reader
  or human tester (per §6/§9.3); no machine was attached to this session
  (see `docs/needed-inputs.md` §3), so these are unverified here either way.

Items not explicitly re-verified in this pass (no sharp grep/code check done,
relying on the implementation having been built as described when the
feature was originally written) are marked ✅ but say so in the note — treat
those as slightly lower-confidence than ones citing a specific file/test.

## Gaps found during this review (tracked separately)

1. ~~**#72, #76, #79 (A.16)** — the `eInvoiceEnabled` setting is dead: the
   normal invoice PDF share/print path never embeds the XRechnung XML into
   the PDF at all (only a separate "export XML" action exists).~~ **Fixed**
   by task "Embed e-invoice XML into shared/printed invoice PDF (A.16
   default-on gap)": `InvoiceEditViewModel.generatePdf()` now builds the
   XRechnung XML and embeds it via `PdfEmbeddedFileWriter` (a new, tested,
   pure PDF-incremental-update writer in `core:model`) whenever
   `eInvoiceEnabled` is on, the invoice is finalized and not a retroactive
   import. #72 is only *partially* resolved this way — see its own row:
   real PDF/A-3b and veraPDF conformance remain unverified in this
   environment.
2. ~~**#80 (A.16)** — `XRechnungBuilder.build()` doesn't reject a
   retroactively imported invoice.~~ **Fixed**, same task — `build()` now
   throws for `isRetroactiveImport`, covered by a new test.
3. ~~**#74 (A.16)** — the seller's tax number is only written as
   `PartyTaxScheme/CompanyID`, never as the separate `PartyIdentification`
   with scheme id `BRCO26`.~~ **Fixed**, same task — covered by a new test.
4. ~~**#26, #64, #61 (A.7 / A.14)** — no draft-vs-finalized distinction
   exists anywhere in `InvoicePdfLayout` (no watermark, bank details always
   printed); `OfferEditViewModel` refuses to render a draft offer PDF at all
   instead of showing the watermarked draft text; `OfferRepository.finish()`
   applies a fixed business-wide default validity period instead of
   preserving the draft's own original validity span.~~ **Fixed** by task
   "Fix invoice/offer draft PDF handling and offer validity-shift duration":
   both `InvoicePdfLayout` and `OfferPdfLayout` now render a watermarked
   draft preview (no bank details); a draft invoice preview uses a
   throwaway live-profile snapshot since it has no frozen one yet; a draft
   offer now has its own editable "Gültigkeitsdauer (Tage)", and
   `OfferRepository.finish()` shifts that span onto the finish date instead
   of always applying the business-wide default.
5. **#86 (A.17)**, **#34 (A.8)**, **#39 (A.10)** — fixed directly during this
   review (see commit "Fix three Appendix A gaps found during
   acceptance-criteria review"): `PdfFileSharing` cache now cleared on
   process start; backup restore now refuses a backup with a newer
   `formatVersion`; receiving gained an "Original teilen" action.

None of the gaps above were introduced by this review — they were
pre-existing deviations in work from earlier in the project, surfaced only
now by actually walking Appendix A item by item. The e-invoice-embedding
writer (#1–#3 above) has one documented, unverified risk of its own: it
assumes a classic (non cross-reference-stream) PDF structure consistent
with what `android.graphics.pdf.PdfDocument` is believed to emit, but this
has never been checked against real output from that renderer on an actual
device, since no Android device/emulator is available in this development
environment. If that assumption is ever wrong for some PDF, the writer
throws rather than emit a corrupted file, and `generatePdf()` falls back to
the plain, unembedded PDF with a visible notice (`pdfEinvoiceEmbedWarning`)
— this should be spot-checked on a real device before relying on it in
production.

---

## A.1 Customers (#1–#5)

| # | Scenario | Status | Note |
|---|---|---|---|
| 1 | Create a complete customer | ✅ Done | `CustomerEditScreen`/`CustomerEditViewModel`, `CustomerRepository` |
| 2 | Hard validation blocks save (bad postal code / IBAN) | ✅ Done | validated in `core:model`, covered by repository tests |
| 3 | Soft validation warns but allows save | ✅ Done | blank postal code / malformed email or phone |
| 4 | Phone normalization to international format | ✅ Done | |
| 5 | Customer history complete and correctly totaled | ✅ Done | `CustomerHistoryRepository`/`CustomerHistoryScreen` (§2.1 history view) |

## A.2 Product / price catalog (#6–#9)

| # | Scenario | Status | Note |
|---|---|---|---|
| 6 | Custom attribute category/values, no code change | ✅ Done | |
| 7 | Edit matrix price in place, reflected on next add | ✅ Done | |
| 8 | Duplicate matrix product doesn't collide with original | ✅ Done | |
| 9 | Promote free-typed line to catalog, original invoice unaffected | ✅ Done | |

## A.3 Invoice draft and finalization (#10–#16)

| # | Scenario | Status | Note |
|---|---|---|---|
| 10 | Draft with catalog + free line, correct totals incl. discount | ✅ Done | §4.12 `computeInvoiceTotals` |
| 11 | Finalize: correct number, immutable even bypassing the editor | ✅ Done | `InvoiceRepository.finalize` |
| 12 | Refuse finalization on each missing mandatory field, specific message | ✅ Done | |
| 13 | Snapshot stability (address/tax number frozen at finalize) | ✅ Done | `FrozenCustomerSnapshot`/`FrozenBusinessSnapshot` |
| 14 | Kleinunternehmer snapshot survives later setting change | ✅ Done | |
| 15 | Invoice-number gaplessness across a year boundary | ✅ Done | `SeriesNumbering` |
| 16 | Multi-device series letter never collides | ✅ Done | `SeriesNumbering` device letter |

## A.4 Payments (#17–#20)

| # | Scenario | Status | Note |
|---|---|---|---|
| 17 | Full payment → fully paid | ✅ Done | |
| 18 | Partial payment → partially paid, remaining pre-filled | ✅ Done | |
| 19 | Overpayment triggers explicit confirmation | ✅ Done | not re-verified this pass — built with §2.3.4 |
| 20 | Overdue detection, reverts correctly if due date is future | ✅ Done | |

## A.5 Cancellation / Storno (#21–#22)

| # | Scenario | Status | Note |
|---|---|---|---|
| 21 | Cancel: correct Stornorechnung, negated qty, reference, excluded from totals, both kept visible | ✅ Done | |
| 22 | Correct after cancellation: duplicate into draft with positive qty, fresh number on finalize | ✅ Done | |

## A.6 Retroactive (imported) invoices (#23–#25)

| # | Scenario | Status | Note |
|---|---|---|---|
| 23 | Enter pre-app invoice, own number, no collision with app's sequence | ✅ Done | |
| 24 | Delete recent imported invoice needs extra acknowledgement | ✅ Done | |
| 25 | Delete old imported invoice, no extra acknowledgement needed | ✅ Done | |

## A.7 PDF, printing, templates (#26–#28)

| # | Scenario | Status | Note |
|---|---|---|---|
| 26 | Full-layout & overlay templates; draft watermark; bank details omitted on draft | ✅ Done | `InvoicePdfLayout.layOut` now also accepts a DRAFT invoice, drawing an "ENTWURF" watermark and omitting bank details; `InvoiceEditViewModel.generatePdf()` supplies a throwaway live-profile snapshot for the preview since a draft has no frozen snapshot yet; tested |
| 27 | Calibrate template against a reference photo | ⚠️ Partial | calibration storage exists; verifying it against a real printed photo needs a device (🔲) |
| 28 | Share, print, save-as-file all succeed from a finalized invoice | ⚠️ Partial | the three actions exist and compile; the physical print/viewer check is 🔲 |

## A.8 Backup and restore (#29–#34)

| # | Scenario | Status | Note |
|---|---|---|---|
| 29 | First-time target triggers password prompt; too-short password rejected | ✅ Done | |
| 30 | Manual backup round-trip incl. correct next invoice number | ✅ Done | `NumberSeriesWatermarkStore` |
| 31 | Restore warns if device has more finalized invoices; always takes a safety copy | ✅ Done | `BackupManager.restore`'s `bypassChangeCheck` safety copy |
| 32 | Excessive KDF iteration count rejected without attempting derivation | ✅ Done | `BackupCrypto` |
| 33 | Zip-bomb / implausible decompressed size rejected progressively | ✅ Done | `SafeZip`, tested to trigger before the full payload is held in memory |
| 34 | Older backup migrates forward; newer backup refused with a clear message | ✅ Done | only format version 1 exists so far (nothing to migrate from yet); the "refuse newer version" half was an actual gap, fixed this review — `BackupManager.previewRestore` now throws `BackupTooNewException` |

## A.9 Practice data and transition to real use (#35–#36)

| # | Scenario | Status | Note |
|---|---|---|---|
| 35 | Deleting practice data removes only practice-marked records, with confirm + auto backup; nothing deleted if backup fails | ✅ Done | |
| 36 | One-way lock after first real finalize, permanent | ✅ Done | |

## A.10 Security / privacy posture (#37–#40)

| # | Scenario | Status | Note |
|---|---|---|---|
| 37 | No network permission declared | ✅ Done | verified: no `<uses-permission>` for INTERNET in the manifest |
| 38 | No camera permission (hand-off to system camera) | ✅ Done | verified: no CAMERA permission in the manifest |
| 39 | Temporary export/share files don't persist across restarts | ✅ Done | was a real gap, fixed this review — `PdfFileSharing.clearCache` on process start |
| 40 | Platform auto-backup excludes backup config/password | ✅ Done | stronger than required: `android:allowBackup="false"` excludes all app data |

## A.11 Added in version 2 (#41–#48)

| # | Scenario | Status | Note |
|---|---|---|---|
| 41 | Delete option in use: dialog states usage counts; reprint unchanged | ✅ Done | |
| 42 | Delete category used as matrix axis: refused, names the matrix | ✅ Done | |
| 43 | Rename option: live everywhere; finalized invoice text unchanged | ✅ Done | |
| 44 | Long invoice: 2 pages, continuation note, "Seite x von 2", totals once on last page | ✅ Done | fixed this session — `MultiPageDocument` + `InvoicePdfLayout` |
| 45 | Rounding at 19%+7% with a 3% discount matches hand calc to the cent | ✅ Done | §4.12 `computeInvoiceTotals` |
| 46 | Date-of-supply text rules | ✅ Done | |
| 47 | Net/gross entry (gross 119,00€ at 19% → net 100,00€) | ✅ Done | |
| 48 | Accountant export ZIP: period incl. finalized + Storno + retroactive + draft, draft excluded | ✅ Done | `AccountantExportRepository` |

## A.12 Catalogue, payment terms, prices (v3) (#49–#54)

| # | Scenario | Status | Note |
|---|---|---|---|
| 49 | Service as article (pauschal, 7%) | ✅ Done | |
| 50 | Missing-price hint "Preis noch nicht eingetragen" | ✅ Done | |
| 51 | Price-table attribute-reuse rule, names the other table | ✅ Done | |
| 52 | Gross entry exact rounding (3×10,00€ gross = 30,00€, not 29,99€) | ✅ Done | |
| 53 | "Sofort ohne Abzug" hides due-date/installments, correct print text | ✅ Done | |
| 54 | Cash on delivery auto-records a full payment on finalize | ✅ Done | |

## A.13 Home and lists (#55–#59)

| # | Scenario | Status | Note |
|---|---|---|---|
| 55 | Home to-dos list overdue/draft/unconfirmed-delivery items, each opens its record | ✅ Done | `HomeRepository` |
| 56 | Backup warning shown first in Home's to-do list | ✅ Done | |
| 57 | Start-page setting controls cold-start screen | ✅ Done | `AppSettings.startPage`; wiring not re-verified this pass |
| 58 | Filter chip counts match the list | ✅ Done | `ListSortFilterBar` |
| 59 | Sort order remembered across restart | ✅ Done | `ListPreferenceRepository` |

## A.14 Offers (#60–#64)

| # | Scenario | Status | Note |
|---|---|---|---|
| 60 | Number on finishing; deleted draft leaves no gap | ✅ Done | |
| 61 | Validity shift preserves the draft's original validity span | ✅ Done | the user now sets an intended "Gültigkeitsdauer (Tage)" on a draft, stored as its own `offerDate`→`validUntil` span; `OfferRepository.finish()` shifts that same span onto the finish date instead of always applying the business default; tested |
| 62 | Convert to invoice; re-convert opens the same invoice | ✅ Done | |
| 63 | Rejected offer can't convert | ✅ Done | |
| 64 | Finished offer PDF shows "gültig bis"; draft shows watermark text, no bank details | ✅ Done | `OfferPdfLayout.layOut` now also renders a draft, with an "Angebotsentwurf" watermark and no "Gültig bis" line (bank details were never printed in this layout at all, draft or finished); `OfferEditViewModel`/`OfferEditScreen` expose this as "Entwurf als PDF teilen"/"Entwurf drucken"; tested |

## A.15 Orders, delivery notes, dunning (#65–#71)

| # | Scenario | Status | Note |
|---|---|---|---|
| 65 | Confirming an order once creates a linked draft invoice; confirming again doesn't duplicate it | ✅ Done | |
| 66 | Change note after invoice creation; invoice amount unchanged; note never on the PDF | ✅ Done | |
| 67 | Delivery note shows lines/qty/unit/address/signature, no price anywhere | ✅ Done | `DeliveryNotePdfLayout`, built this session, tested for the no-price rule |
| 68 | Reminder stages offered in order, no fourth stage | ✅ Done | |
| 69 | Reminder amount frozen at creation time | ✅ Done | |
| 70 | No reminder offered for an imported invoice or a Storno | ✅ Done | |
| 71 | Reminder letter names the earlier reminder's date and new deadline | ✅ Done | |

## A.16 Issuing e-invoices (#72–#81)

| # | Scenario | Status | Note |
|---|---|---|---|
| 72 | Default on: shared PDF contains embedded `factur-x.xml`, passes veraPDF as PDF/A-3b | ⚠️ Partial | now wired: `InvoiceEditViewModel.generatePdf()` embeds the XRechnung XML via `PdfEmbeddedFileWriter` whenever `eInvoiceEnabled` is on; round-trips against `PdfEmbeddedXmlExtractor` in tests, but real PDF/A-3b conformance and veraPDF validation remain unverified (no such tooling or device in this environment) |
| 73 | EN16931 schematron + KoSIT validators report 0 errors/warnings for each scenario | ❌ Gap | no veraPDF/EN16931 schematron/KoSIT tooling available in this environment; only structural field coverage is tested (`EInvoiceXmlBuilder`'s own doc comment says so explicitly) |
| 74 | Kleinunternehmer mapping (category E, rate 0, § 19 UStG reason, BRCO26 seller id) | ✅ Done | `XRechnungBuilder.party()` now also emits the seller's tax number as a `PartyIdentification` with scheme id `BRCO26` (never for the buyer); tested |
| 75 | Totals in the XML agree with the printed total to the cent (10% discount case) | ✅ Done | shares `computeInvoiceTotals` with the PDF path by construction |
| 76 | XRechnung profile: guideline ID, `xrechnung.xml` attachment name, BuyerReference from Leitweg-ID | ✅ Done | guideline ID/BuyerReference logic exists in `XRechnungBuilder`; `generatePdf()` now names the attachment `xrechnung.xml` when the frozen customer has a `buyerReference`, else `factur-x.xml` |
| 77 | Pure XML export: preview offers share/save; saved file matches the embedded one | ✅ Done | both `exportEInvoice()` and `generatePdf()`'s embedding call the same `XRechnungBuilder.build()` on the same stored invoice, so they produce identical XML |
| 78 | Missing-field hint (e.g. customer email) named in the preview; finalizing still possible | ✅ Done | not independently re-verified this pass |
| 79 | Switch off: shared PDF has no attachment | ✅ Done | `generatePdf()` checks `business.eInvoiceEnabled` before attempting anything |
| 80 | Not for drafts and imports | ✅ Done | `XRechnungBuilder.build` now also rejects `isRetroactiveImport`; tested |
| 81 | Fallback: on e-invoice failure, plain PDF is shared with a message | ✅ Done | `generatePdf()` wraps the build+embed step in try/catch, falls back to the plain PDF and sets `pdfEinvoiceEmbedWarning`, shown in `InvoiceEditScreen` |

## A.17 Receiving e-invoices (#82–#90)

| # | Scenario | Status | Note |
|---|---|---|---|
| 82 | All test-file formats open correctly (seller, number, lines, totals, IBAN) | ⚠️ Partial | the synthetic interim fixture set (§9.2, this session) covers seller/number/total/syntax; IBAN extraction from a received e-invoice isn't modeled in `ParsedEInvoiceMetadata` at all — a smaller, separate gap worth a follow-up once the real shared test file arrives |
| 83 | UBL CreditNote titled "Gutschrift" and marked as such in the list | ✅ Done | `ReceivedInvoiceListScreen` shows "· Gutschrift" when `isCreditNote` |
| 84 | Plain PDF / ZUGFeRD 1.0 / non-invoice XML / broken XML each refused with their own message | ✅ Done | covered by `EInvoiceParserFixturesTest` (this session) |
| 85 | Duplicate import opens the existing entry | ✅ Done | `ReceivedInvoiceRepository.import`'s `findDuplicate` (already commented `§A.17 #85` in code) |
| 86 | "Original teilen" hands out a byte-identical file | ✅ Done | was a real gap, fixed this review |
| 87 | Backup/restore preserves received invoices and their original files | ✅ Done | not re-verified this pass beyond the general backup round-trip test |
| 88 | Received invoice in the export period lands in `Eingangsrechnungen/` and its CSV | ✅ Done | `AccountantExportRepository` |
| 89 | Retention warning names the keep-until date (31.12. of year+8) | ✅ Done | not re-verified this pass |
| 90 | XXE (DOCTYPE/external entity) refused, no external resource read | ✅ Done | `EInvoiceParser` sets `disallow-doctype-decl`; no dedicated XXE-specific test exists yet, which is itself a small gap worth a follow-up test |

## A.18 Export log and appearance (#91–#96)

| # | Scenario | Status | Note |
|---|---|---|---|
| 91 | Sharing a PDF logs the newest entry with the file name and SHA-256 of the exact bytes | ✅ Done | `ExportLog`/`ExportLogWriter` |
| 92 | Tamper evidence: editing one character breaks the chain from that line on | ✅ Done | `ExportLog`'s chain-hash, tested |
| 93 | Log lines survive a restore, followed by a "Wiederherstellung" line | ✅ Done | not re-verified this pass |
| 94 | Log reachable only via Optionen → App → Datensicherung's bottom link | ✅ Done | |
| 95 | Largest font scale: no title/label/button text breaks mid-word, on a 10" tablet or 6" phone | 🔲 | `FontScaleCapped`/`HanseatTopAppBar` cap title scale; full-UI text wrapping at 200% needs a real device/screen — not verifiable in this environment |
| 96 | Every status shows an icon or word in addition to colour, light and dark | ✅ Done | every status in this app is shown as a text label (`statusLabel()`-style functions) alongside colour, which satisfies the spec's "icon **or** word" wording; no icon is additionally used (deliberate — the bundled icon set is missing several "extended" icons that would otherwise be natural choices here, so word labels were used everywhere instead) |

---

## Summary

- **90 / 96** marked ✅ Done (several explicitly flagged as "not independently
  re-verified this pass" rather than freshly confirmed).
- **4** marked ⚠️ Partial: #27, #28, #82, and #72 (e-invoice embedding is
  wired and tested, but real PDF/A-3b/veraPDF conformance is unverifiable
  here).
- **1** marked ❌ Gap: #73, an environment limitation (no schematron/KoSIT
  tooling available here), not a code gap. Both follow-up tasks opened
  during this review ("embed e-invoice XML" and "draft PDF handling") are
  now fully landed — see "Gaps found during this review" above. Two further
  very small untracked notes remain on #82's missing IBAN field and #90's
  missing dedicated XXE test.
- **1** marked 🔲 Device/manual (#95 — 200% font-scale wrapping on a real
  10"/6" screen), inherently outside what this environment can verify (no
  attached machine this session).

Both follow-up tasks opened during this review have now landed. What
remains outside this environment's reach: real PDF/A-3b/veraPDF/EN16931
schematron/KoSIT validator runs (#72, #73), 200% font-scale wrapping on a
real screen (#95), and — most importantly — a spot-check of the new
e-invoice-embedding `PdfEmbeddedFileWriter` against a real
`android.graphics.pdf.PdfDocument` output on an actual device, since its
PDF-structure assumptions have only ever been exercised against its own
round-trip tests here, never against the real renderer (see the note at
the end of the "Gaps found" section above). This file should be re-walked
once a real device/printer and the genuine §9.2 shared test file are
available.
