package de.hanseat.core.model

/**
 * §2.19: first-start welcome/consent texts and the in-app legal texts. [CURRENT_VERSION] is
 * bumped whenever the wording changes in a way that needs every user to confirm again — see
 * [AppSettings.legalTextsConsentedVersion]/[AppSettings.legalTextsConsentedAtEpochSeconds].
 *
 * These are working drafts, not final legal texts — [LEGAL_DRAFT_DISCLAIMER] says so in the app
 * itself, exactly as the spec requires, pending real lawyer review (§8.1 TARGET).
 */
object LegalTexts {
    const val CURRENT_VERSION = 1

    const val LEGAL_DRAFT_DISCLAIMER =
        "Diese Texte sind Arbeitsentwürfe und noch nicht anwaltlich geprüft. Sie werden vor einer " +
            "Veröffentlichung durch endgültige, rechtlich geprüfte Fassungen ersetzt."

    val WELCOME_TEXT = """
        Willkommen bei Hanseat.

        Alle Daten, die Sie in dieser App erfassen, bleiben ausschließlich auf diesem Gerät. Es
        gibt keinen Server und keine Cloud-Anbindung — nichts wird automatisch irgendwohin
        übertragen. Das bedeutet auch: Für die Sicherung, den Schutz und die Richtigkeit Ihrer
        Daten sind Sie selbst verantwortlich. Bitte richten Sie zeitnah eine regelmäßige
        Datensicherung ein (Einstellungen → Datensicherung).
    """.trimIndent()

    val CONFIRMATION_BUSINESS_USE =
        "Ich nutze diese App ausschließlich für gewerbliche oder selbstständige Zwecke " +
            "(Unternehmer im Sinne von § 14 BGB), nicht als Verbraucher."

    val CONFIRMATION_TERMS_ACCEPTED =
        "Ich habe die Nutzungsbedingungen, einschließlich der darin enthaltenen " +
            "Haftungsbeschränkung, gelesen und akzeptiere sie."

    val CONFIRMATION_RESPONSIBILITY =
        "Mir ist bewusst, dass ich selbst verantwortlich bin für: die inhaltliche und steuerliche " +
            "Richtigkeit meiner Rechnungen, die Einhaltung gesetzlicher Aufbewahrungsfristen, den " +
            "Datenschutz gegenüber meinen Kunden, die Sicherheit dieses Geräts und regelmäßige " +
            "Datensicherungen. Diese App ersetzt keine Steuer- oder Rechtsberatung."

    val ALL_CONFIRMATIONS = listOf(CONFIRMATION_BUSINESS_USE, CONFIRMATION_TERMS_ACCEPTED, CONFIRMATION_RESPONSIBILITY)

    val TERMS_OF_USE = """
        Nutzungsbedingungen (Arbeitsentwurf)

        1. Geltungsbereich
        Diese Nutzungsbedingungen gelten für die Nutzung der App "Hanseat" (Arbeitstitel; der
        endgültige Name steht noch nicht fest). Die App richtet sich ausschließlich an
        Unternehmer im Sinne von § 14 BGB; eine Nutzung als Verbraucher ist nicht vorgesehen.

        2. Leistungsbeschreibung
        Die App unterstützt bei der Erstellung von Rechnungen, Angeboten und zugehörigen
        Dokumenten sowie bei der E-Rechnungs-Verarbeitung. Alle Daten werden ausschließlich lokal
        auf dem Gerät des Nutzers gespeichert. Es besteht keine serverseitige Datenhaltung und
        keine automatische Synchronisation.

        3. Pflichten des Nutzers
        Der Nutzer ist allein verantwortlich für die inhaltliche und steuerliche Richtigkeit der
        mit der App erstellten Dokumente, die Einhaltung gesetzlicher Aufbewahrungspflichten
        (insbesondere § 147 AO), den Datenschutz gegenüber eigenen Kunden, die Sicherheit des
        verwendeten Geräts sowie die regelmäßige Sicherung der eigenen Daten. Ein Datenverlust
        durch Gerätedefekt, -verlust oder fehlende Sicherung fällt in den Verantwortungsbereich
        des Nutzers.

        4. Haftungsbeschränkung
        Die App wird "wie besehen" ohne Gewährleistung für ständige Verfügbarkeit, Fehlerfreiheit
        oder Eignung für einen bestimmten Zweck bereitgestellt. Eine Haftung für mittelbare
        Schäden, entgangenen Gewinn oder Datenverlust ist, soweit gesetzlich zulässig,
        ausgeschlossen. Die Haftung für Vorsatz und grobe Fahrlässigkeit sowie nach dem
        Produkthaftungsgesetz bleibt unberührt.

        5. Keine Steuer- oder Rechtsberatung
        Die App ist ein Werkzeug zur Dokumentenerstellung. Sie ersetzt keine individuelle Steuer-
        oder Rechtsberatung. Bei Unsicherheiten zu steuerlichen oder rechtlichen Fragen sollte ein
        Steuerberater oder Rechtsanwalt konsultiert werden.

        6. Änderungen
        Änderungen dieser Nutzungsbedingungen werden mit einer neuen Versionsnummer versehen; bei
        inhaltlich relevanten Änderungen wird erneut um Zustimmung gebeten.
    """.trimIndent()

    val PRIVACY_NOTICE = """
        Datenschutzhinweis (Arbeitsentwurf)

        Diese App speichert alle eingegebenen Daten (Kunden, Rechnungen, Angebote, Aufträge,
        Zahlungen, empfangene E-Rechnungen, Einstellungen) ausschließlich lokal auf dem Gerät, auf
        dem die App installiert ist. Es findet keine Übertragung an den Hersteller, an
        Werbenetzwerke oder an sonstige Dritte statt; die App stellt selbst keine Verbindung zu
        einem Server oder einer Cloud her.

        Eine Datensicherung (Backup) wird, sofern vom Nutzer eingerichtet, an einen vom Nutzer
        selbst gewählten Speicherort geschrieben (z. B. einen lokal eingebundenen Cloud-Speicher-
        Ordner). Die App selbst kommuniziert dabei nicht direkt mit einem Cloud-Anbieter — das
        geschieht ausschließlich über die vom Betriebssystem bereitgestellte Speicherzugriffs-
        Schnittstelle.

        Da die App personenbezogene Daten von Kunden des Nutzers verarbeitet (z. B. Name,
        Adresse), ist der Nutzer selbst verantwortliche Stelle im Sinne der
        Datenschutz-Grundverordnung (DSGVO) gegenüber seinen eigenen Kunden.

        Diese App enthält keine Analyse-, Tracking- oder Werbe-Software von Drittanbietern.
    """.trimIndent()

    val KEYBOARD_SHORTCUTS_NOTE =
        "Diese Version der App definiert keine eigenen Tastenkombinationen; die Bedienung " +
            "erfolgt über Berührung bzw. die Standard-Navigationselemente des Geräts."

    val SUPPORT_CONTACT_PLACEHOLDER = "support@hanseat-app.example (Platzhalter — vor Veröffentlichung durch eine echte Kontaktadresse ersetzen)"

    /** §2.17: fonts bundled offline; all Google Fonts, licensed under the SIL Open Font License 1.1. */
    val FONT_LICENSES = listOf(
        "DM Sans — Colophon Foundry, SIL Open Font License 1.1",
        "DM Mono — Colophon Foundry, SIL Open Font License 1.1",
        "Atkinson Hyperlegible — Braille Institute of America, SIL Open Font License 1.1",
    )

    val OPEN_SOURCE_NOTICE =
        "Diese App verwendet neben den oben genannten Schriften verschiedene Open-Source-" +
            "Bibliotheken (u. a. AndroidX/Jetpack, Kotlin Coroutines, Room). Eine vollständige, " +
            "automatisch erzeugte Liste aller Bibliotheken samt Lizenztexten ist für eine " +
            "spätere Version vorgesehen."
}
