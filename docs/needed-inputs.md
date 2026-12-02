# Inputs needed from you — Hanseat (working title) rebuild

Living checklist of things only you can supply or decide. I'll keep this updated as we go; check items off or edit the proposals directly.

Spec in use: `CHC-KON-Functional-Specification-261202-v3.pdf` (version 3, 02.12.2026).

## 1. Test fixtures (blocking the e-invoicing test suite)

The spec (§9.2, Appendix A.17) assumes a shared test-files ZIP and a manual test script. Please supply:

- **`CHC-KON-Testdateien-Dateiformate-261202-v1.zip`**, which per §9.2 should contain, each with an expected-result note (`LIESMICH`/readme):
  - an XRechnung **UBL** invoice
  - an XRechnung **UBL credit note**
  - an XRechnung **CII** file
  - a **ZUGFeRD PDF** (2.x/Factur-X, valid)
  - an **XRechnung embedded inside a PDF**
  - a **plain PDF** with no e-invoice data at all (expected: rejected as "normale PDF-Rechnung")
  - a **ZUGFeRD 1.0** file, pre-2017 (expected: rejected, "not supported" message)
  - an **XML that is not an invoice** (expected: rejected)
  - a **broken/malformed XML** file (expected: rejected)
- The **reference test page**, test cases **TF00–TF37** (step-by-step manual test script, in German, written for a non-technical tester).

**Until these arrive**, I'll write my own equivalent fixtures (valid UBL/CII/ZUGFeRD samples, a ZUGFeRD 1.0 sample, broken/non-invoice XML, a plain PDF) straight from the spec's own rules in §2.13/§2.14/Appendix A.16–17, and swap in your real files once supplied — results should be equivalent, but your real files are the ground truth for sign-off.

## 2. Milestone 1 scope — proposed TARGET items

You asked for "Part A plus specific TARGET items." Part A ([BUILT], §§1–7) is the whole first milestone regardless. From §8.1's T1–T18, here's my proposed shortlist to pull into Milestone 1 — **please confirm, trim, or add to this list**:

| # | Item | Why it fits M1 | Why I didn't include others |
|---|------|-----------------|-------------------------------|
| T9 | Kleinbetragsrechnung (≤250€ invoices without recipient address, §33 UStDV) | Fully specified rule, small, directly extends the invoice finalization logic already being built | — |
| T10 | Customer anonymisation (GDPR Art. 17 vs. §147 AO retention) | Fully specified single action, extends customer deletion logic already being built | — |
| T11 | Multi-page offers and delivery notes | Reuses the invoice pagination engine (§2.4, already [BUILT]) instead of the current 30-line cap — cheap once invoices paginate | — |
| T8 | Open e-invoices from other apps ("open with"/share-target for PDF/XML) | Small (Android intent-filter registration), directly complements §2.14 receiving flow already in scope | — |
|   | *(excluded for now)* | | T1/T2/T4/T16 are release/process items, not features — defer to actual release prep. T5–T7 (completeness check, hand-over assistant, DATEV) are substantial and depend on the full accountant-export flow being solid first. T12 (internal delivery note) and T17 (Verfahrensdokumentation) have "content open" / open scope per the spec itself — need your input before they're buildable. T13 (logo/accent on PDFs), T14 (CSV import), T15 (bulk invoice import) are good Milestone-2 candidates. T18 (naming) is resolved below. |

If you'd rather swap any of these, just tell me and I'll update this table.

## 3. Device verification

No machine is currently attached to this session (Remote Control shows no folders). Per your answer, once you have a machine with a connected Android device/Android Studio running Claude Code's Remote Control (Claude desktop app → Settings → Claude Code → Remote Control), tell me and I'll request that folder so this session can drive real builds, printing, and the §6/§9.3 gate checks directly.

Until then, I'll build, compile, and run JVM/Robolectric-level unit tests here (Android SDK command-line tools will be installed in this container for that), but anything needing a real screen, printer, Bluetooth keyboard, or on-device veraPDF/KoSIT run stays blocked until the machine is attached.

## 4. Naming — resolved

App name / working brand: **"Hanseat"** (explicitly a working title, not final — T18 stays open for the eventual public name). Repo: `Bruce_Rebuild2`. I'll use `Hanseat` as the visible app name and a placeholder package namespace (e.g. `de.hanseat.app`) until you give a final one.

## 5. Things I'll proceed on with reasonable defaults (flag if you disagree)

- **DATEV export (T7)**: "details open, waiting for pilot's tax office" — I'll implement SKR03/SKR04 as a settings choice and a collective customer account by default, clearly marked as a placeholder pending real tax-office feedback.
- **Legal texts (§2.19, §4.11, T3)**: will ship as working drafts clearly marked "not yet lawyer-reviewed," exactly as the spec's own reference app does.
- **Release signing (T1)**: debug-signed builds for now; real release signing is a pre-launch step, not a Milestone 1 concern.
- **Retention period (§4.9)**: implemented as a named constant (currently 8 years) with a comment to recheck before relying on it, per the spec's own instruction.

---
*Last updated: 02.12.2026. I'll keep this file current — it's the place to look if you forget what's still open.*
