package com.dev.julian09.financeserver.mail;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.mail.internet.MimeBodyPart;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Each provider's email bodies in the shape they are sent, with invented names, keys, account digits and amounts. */
class ReceiptParsersTest {

    // The order Spring gives them through @Order
    private static final ReceiptParsers PARSERS = new ReceiptParsers(
            List.of(new BancolombiaReader(), new RappiCuentaReader(), new RappiCardReader(), new UberReader()));

    @Test
    void aBancolombiaPaymentIsAnExpenseOfThatProduct() {
        ParsedReceipt r = PARSERS.parse("""
                Bancolombia: Pagaste $98,120.45 a Banco Demo S A Comerc desde tu producto 4471 el 26/10/2026 21:33:20. \
                ¿Dudas? Llamanos al 6045109095. Estamos cerca
                """).orElseThrow();
        assertThat(r).isEqualTo(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("98120.4500"),
                Instant.parse("2026-10-27T02:33:20Z"), "Banco Demo S A Comerc", "4471"));
    }

    @Test
    void aBancolombiaTransferReceivedIsAnIncomeFromTheSender() {
        ParsedReceipt r = PARSERS.parse("""
                Bancolombia: Ana, recibiste una transferencia de CARLOS RUIZ MORA por $3,000.00 en tu cuenta *4471 \
                conectada a la llave xx  el 26/10/26 a las 12:53. Con llaves es de una y gratis. Dudas al 018000912345.
                """).orElseThrow();
        assertThat(r).isEqualTo(new ParsedReceipt("BANCOLOMBIA", "INCOME", new BigDecimal("3000.0000"),
                Instant.parse("2026-10-26T17:53:00Z"), "CARLOS RUIZ MORA", "4471"));
    }

    @Test
    void aBancolombiaCardPurchaseIsAnExpenseAtThatMerchant() {
        // As MailListener leaves the HTML-only email, entities still in
        String direct = """
                ¡Listo! Todo sali&oacute; bien con tus movimientos Bancolombia: Compraste COP24.900,00 en ALMACENES DEMO INVE \
                con tu T.Cred *8812, el 28/10/2026 a las 09:02. Si tienes dudas, encuentranos aqui: 6045109095 o 018000931987.
                """;
        ParsedReceipt expected = new ParsedReceipt("BANCOLOMBIA_TC", "EXPENSE", new BigDecimal("24900.0000"),
                Instant.parse("2026-10-28T14:02:00Z"), "ALMACENES DEMO INVE", "8812");
        assertThat(PARSERS.parse(direct)).contains(expected);
        // The same email forwarded from Gmail
        assertThat(PARSERS.parse("""
                [image: yellow-icon] ¡Listo! Todo salió bien con tus movimientos Bancolombia: Compraste COP24.900,00 en \
                ALMACENES DEMO INVE con tu T.Cred *8812, el 28/10/2026 a las 09:02. Si tienes dudas, encuentranos aqui: \
                6045109095 <(604)%20510-9095> o 018000931987.
                """)).contains(expected);
    }

    @Test
    void aRappiCardPurchaseReadsItsLabelledLines() {
        ParsedReceipt r = PARSERS.parse("""
                ¡Hola, ANA PEREZ!
                Realizaste una compra con tu RappiCard.

                Detalle de tu transacción:

                Monto

                $22.980

                Método de pago

                *3320

                No. de autorización

                100200

                Comercio

                Tienda Demo

                Fecha de la transacción

                2026-10-26 19:16:04
                """).orElseThrow();
        assertThat(r).isEqualTo(new ParsedReceipt("RAPPICARD", "EXPENSE", new BigDecimal("22980.0000"),
                Instant.parse("2026-10-27T00:16:04Z"), "Tienda Demo", "3320"));
        // Some come without the greeting
        assertThat(PARSERS.parse("Detalle de tu transacción:\n\nMonto\n\n$16.300\n\nMétodo de pago\n\n*3320\n\n"
                + "No. de autorización\n\n300400\n\nComercio\n\nRAPPI\n\nFecha de la transacción\n\n2026-10-24 21:18:36\n"))
                .get().extracting(ParsedReceipt::amount, ParsedReceipt::merchant)
                .containsExactly(new BigDecimal("16300.0000"), "RAPPI");
    }

    @Test
    void aBancolombiaTransferSentThroughAKeyIsAnExpenseToThatPerson() {
        assertThat(PARSERS.parse("Bancolombia: ANA, transferiste $250,000.00 la llave @demo123 desde tu cuenta *4471 "
                + "a Ana Maria Perez Gomez el 29/10/26 a las 10:36. Con Bre-b es de una y gratis. Dudas al 018000912345."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("250000.0000"),
                        Instant.parse("2026-10-29T15:36:00Z"), "Ana Maria Perez Gomez", "4471"));
    }

    @Test
    void aBancolombiaTransferToAKeyNamesWhoGotItWhetherTheKeyIsAnAliasOrAPhone() {
        assertThat(PARSERS.parse("Bancolombia: ANA, transferiste $10,000.00 a la llave @demo654 desde tu cuenta *4471 a "
                + "CARLOS ANDRES el 28/11/26 a las 12:12. Con Bre-b es de una y gratis. Dudas al 018000912345."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("10000.0000"),
                        Instant.parse("2026-11-28T17:12:00Z"), "CARLOS ANDRES", "4471"));
        assertThat(PARSERS.parse("Bancolombia: ANA, transferiste $1,300.00 a la llave 3000000000 desde tu cuenta *4471 a "
                + "LUIS FERNANDO DIAZ ROJAS el 26/11/26 a las 11:07. Con Bre-b es de una y gratis. Dudas al 018000912345."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("1300.0000"),
                        Instant.parse("2026-11-26T16:07:00Z"), "LUIS FERNANDO DIAZ ROJAS", "4471"));
    }

    @Test
    void aBancolombiaPseTransferIsAnExpenseAtTheBiller() {
        // «desde producto» and a date without «el»; the double space before «desde» is as Bancolombia sends it
        assertThat(PARSERS.parse("Bancolombia: Transferiste $48,250.00 por Boton Bancolombia a EMPRESA DE ACUEDUCTO DEMO SA  "
                + "desde producto *4471. 05/11/2026 08:07:45 ¿Dudas? 018000931987."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("48250.0000"),
                        Instant.parse("2026-11-05T13:07:45Z"), "EMPRESA DE ACUEDUCTO DEMO SA", "4471"));
    }

    @Test
    void aBancolombiaQrPaymentIsAnExpenseToTheKey() {
        // No merchant in the mail, so the key stands in for it; the payer's name before «pagaste» may be the full one
        assertThat(PARSERS.parse("Bancolombia: ANA PEREZ pagaste $27,800.00 por codigo QR desde tu cuenta *4471 a la llave "
                + "0099112233 el 09/11/2026 a las 22:15. Con codigo QR es facil y de una. Dudas al 018000912345."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("27800.0000"),
                        Instant.parse("2026-11-10T03:15:00Z"), "0099112233", "4471"));
        assertThat(PARSERS.parse("Bancolombia: ANA MARIA PEREZ GOMEZ pagaste $170,000.00 por codigo QR desde tu cuenta *4471 a la "
                + "llave 0011223344 el 27/11/2026 a las 13:52. Con codigo QR es facil y de una. Dudas al 018000912345."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("170000.0000"),
                        Instant.parse("2026-11-27T18:52:00Z"), "0011223344", "4471"));
    }

    @Test
    void aBancolombiaTransferToAnAccountAndAPayrollPaymentAreRead() {
        assertThat(PARSERS.parse("Bancolombia: Transferiste $6,600.00 desde tu cuenta *4471 a la cuenta *1000200030 el 29/10/26 "
                + "a las 11:50. ¿Dudas? Llamanos al 018000931987."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("6600.0000"),
                        Instant.parse("2026-10-29T16:50:00Z"), "cuenta *1000200030", "4471"));
        assertThat(PARSERS.parse("Bancolombia: Recibiste un pago de Nomina de EMPRESA DEMO por $400,000.00 en tu cuenta de "
                + "Ahorros el 29/10/2026 a las 12:46. Si tienes dudas, llamanos al 018000931987."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "INCOME", new BigDecimal("400000.0000"),
                        Instant.parse("2026-10-29T17:46:00Z"), "Nomina de EMPRESA DEMO", null));
    }

    @Test
    void aBancolombiaTransferToAnAccountWithoutCentsIsRead() {
        assertThat(PARSERS.parse("Bancolombia: Transferiste $30,000 desde tu cuenta *4471 a la cuenta *40000500060 el 27/11/2026 "
                + "a las 22:21. ¿Dudas? Llamanos al 018000931987. Estamos cerca."))
                .contains(new ParsedReceipt("BANCOLOMBIA", "EXPENSE", new BigDecimal("30000.0000"),
                        Instant.parse("2026-11-28T03:21:00Z"), "cuenta *40000500060", "4471"));
    }

    @Test
    void everyBancolombiaAlertIsReadFromItsHtmlOnlyEmail() throws Exception {
        // The alert sits in one cell after the «¡Listo!» heading; the rest of the email is tips and contact numbers
        String[][] cases = {
            {"Bancolombia: ANA, transferiste $10,000.00 a la llave @demo654 desde tu cuenta *4471 a CARLOS ANDRES el 28/11/26 a las "
                + "12:12. Con Bre-b es de una y gratis. Dudas al 018000912345.", "EXPENSE", "10000", "CARLOS ANDRES"},
            {"Bancolombia: Recibiste un pago de Nomina de EMPRESA DEMO por $512,000.00 en tu cuenta de Ahorros el 27/11/2026 a las "
                + "12:19. Si tienes dudas, llamanos al 018000931987. A tu lado siempre.", "INCOME", "512000", "Nomina de EMPRESA DEMO"},
            {"Bancolombia: ANA MARIA PEREZ GOMEZ pagaste $170,000.00 por codigo QR desde tu cuenta *4471 a la llave 0011223344 el "
                + "27/11/2026 a las 13:52. Con codigo QR es facil y de una.", "EXPENSE", "170000", "0011223344"},
            {"Bancolombia: Ana, recibiste una transferencia de CARLOS RUIZ MORA por $3,250.00 en tu cuenta *4471 conectada a la llave "
                + "3000000000 el 27/11/26 a las 21:33. Con llaves es de una y gratis.", "INCOME", "3250", "CARLOS RUIZ MORA"},
            {"Bancolombia: Transferiste $30,000 desde tu cuenta *4471 a la cuenta *40000500060 el 27/11/2026 a las 22:21. ¿Dudas? "
                + "Llamanos al 018000931987.", "EXPENSE", "30000", "cuenta *40000500060"},
        };
        for (String[] c : cases) {
            MimeBodyPart html = new MimeBodyPart();
            html.setContent("<html><head><style>.blue_text { font-size: 13px; }</style></head><body><table><tbody>"
                    + "<tr><td>&iexcl;Listo!</td></tr><tr><td>Todo sali&oacute; bien con tus movimientos</td></tr>"
                    + "<tr><td align='left' valign='top'><b style='font-weight: normal;'>" + c[0] + "</b> <br> </td></tr>"
                    + "<tr><td>Verifica que la persona a quien le transfieras plata s&iacute; la reciba.</td></tr>"
                    + "<tr><td>&iquest;Tienes dudas? Ll&aacute;manos y las resolvemos.</td></tr></tbody></table></body></html>", "text/html");
            html.setHeader("Content-Type", "text/html; charset=utf-8");
            assertThat(PARSERS.parse(MailListener.text(html))).as(c[0])
                    .get().extracting(ParsedReceipt::type, r -> r.amount().stripTrailingZeros().toPlainString(), ParsedReceipt::merchant)
                    .containsExactly(c[1], c[2], c[3]);
        }
    }

    @Test
    void moneyReceivedInRappiCuentaIsAnIncomeFromThatBank() {
        assertThat(PARSERS.parse("¡Hola, Ana!\n¡Recibiste una transferencia de dinero directamente en tu RappiCuenta! "
                + "Esta transferencia se realizó a través de tus llaves.\nAquí los detalles:\nMonto recibido\n$250.000\nBanco\nBancolombia\n"
                + "Nro. de transacción\n1234567\nFecha de la transacción\n29 de octubre de 2026\nHora de la transacción\n10:36 am\n"))
                .contains(new ParsedReceipt("RAPPICUENTA", "INCOME", new BigDecimal("250000.0000"),
                        Instant.parse("2026-10-29T15:36:00Z"), "Bancolombia", null));
    }

    @Test
    void theRappiCuentaInterestSummaryIsAnIncomeDatedByArrival() throws Exception {
        MimeBodyPart html = new MimeBodyPart();
        html.setContent("<div>&iexcl;Hola, Luz!</div><div>Este es el resumen de la rentabilidad que ganaste este mes por ahorrar en tu cuenta:</div>"
                + "<div>Aqu&iacute; los detalles:</div><table><tr><td>Rentabilidad de Marzo</td></tr><tr><td>$12.345,67</td></tr>"
                + "<tr><td>Fecha de corte</td></tr><tr><td>01 de marzo de 2027</td></tr><tr><td>Intereses retenidos</td></tr>"
                + "<tr><td>$12345.67</td></tr></table><div>Producto de RappiPay Compa&ntilde;&iacute;a de Financiamiento S.A.</div>", "text/html");
        html.setHeader("Content-Type", "text/html; charset=utf-8");
        assertThat(PARSERS.parse(MailListener.text(html)))
                .contains(new ParsedReceipt("RAPPICUENTA", "INCOME", new BigDecimal("12345.6700"), null, "Rentabilidad RappiCuenta", null));
    }

    @Test
    void moneyReceivedInRappiCuentaForwardedByHandKeepsItsRowsApartWithDashes() {
        // Gmail's plain text of a hand forward separates the rows with lines of dashes
        assertThat(PARSERS.parse("---------- Forwarded message ---------\nDe: RappiPay <noreply@rappipay.co>\nSubject: Tu dinero ya está disponible.\n"
                + "¡Hola, Ana!\n¡Recibiste una transferencia de dinero directamente en tu RappiCuenta! Esta transferencia se realizó "
                + "a través de tus llaves.\nAquí los detalles:\nMonto recibido\n$100.000\n------------------------------\nBanco\nBancolombia\n"
                + "------------------------------\nNro. de transacción\n7654321\n------------------------------\nFecha de la transacción\n"
                + "03 de noviembre de 2026\n------------------------------\nHora de la transacción\n10:11 pm\n¿Necesitas ayuda?"))
                .contains(new ParsedReceipt("RAPPICUENTA", "INCOME", new BigDecimal("100000.0000"),
                        Instant.parse("2026-11-04T03:11:00Z"), "Bancolombia", null));
    }

    @Test
    void anHtmlRappiCardEmailKeepsItsLabelsAfterTheEntitiesAreDecoded() throws Exception {
        MimeBodyPart html = new MimeBodyPart();
        html.setContent("<style>td { color: red; }</style><div>Realizaste una compra con tu RappiCard.</div><div>Detalle de tu "
                + "transacci&oacute;n:</div><div>Monto</div><div>$14.300</div><div>M&eacute;todo de pago</div><div>*3320</div>"
                + "<div>No. de autorizaci&oacute;n</div><div>500600</div><div>Comercio</div><div>KFC</div>"
                + "<div>Fecha de la transacci&oacute;n</div><div>2026-10-28 13:00:35</div>", "text/html");
        html.setHeader("Content-Type", "text/html; charset=utf-8");
        assertThat(PARSERS.parse(MailListener.text(html)))
                .get().extracting(ParsedReceipt::amount, ParsedReceipt::merchant, ParsedReceipt::lastDigits)
                .containsExactly(new BigDecimal("14300.0000"), "KFC", "3320");
    }

    @Test
    void aBancolombiaCreditCardPurchaseIsItsOwnProvider() {
        // T.Cred → BANCOLOMBIA_TC; «desde tu producto» stays the account (aBancolombiaPaymentIsAnExpenseOfThatProduct)
        assertThat(PARSERS.parse("Bancolombia: Compraste $2.979,00 en RAPPI COLOMBIA con tu T.Cred *8812, el 01/11/2026 a las 15:01."))
                .contains(new ParsedReceipt("BANCOLOMBIA_TC", "EXPENSE", new BigDecimal("2979.0000"),
                        Instant.parse("2026-11-01T20:01:00Z"), "RAPPI COLOMBIA", "8812"));
    }

    @Test
    void anUberReceiptIsAnExpenseOfThePaymentTimeAndCard() {
        // Only the lines the reader needs; the header's 10:05 AM is the request time
        String body = "Nov 2, 2026\n10:05\u202fAM\nThanks for riding, Ana\n\nTotal COP\u00a04,917\n\nTrip fare COP 4,917\n\nPayments\n\n"
                + "Mastercard \u2022\u2022\u2022\u20227741 (Demo CC) COP\u00a04,917\n11/2/26 10:24\u202fAM\n\nWant to switch your payment method?";
        assertThat(PARSERS.parse(body)).contains(new ParsedReceipt("UBER", "EXPENSE", new BigDecimal("4917.0000"),
                Instant.parse("2026-11-02T15:24:00Z"), "Uber", "7741"));
        assertThat(PARSERS.parse(body.replace("10:24\u202fAM", "1:24 PM"))).get().extracting(ParsedReceipt::occurredAt)
                .isEqualTo(Instant.parse("2026-11-02T18:24:00Z"));
    }

    @Test
    void anHtmlOnlyUberReceiptWithTheTotalInSeparateCellsIsRead() {
        // The HTML cells leave a line break between «Total» and «COP»
        String body = "Thanks for riding, Ana\nTotal\n COP 11,954\n\n Trip fare COP 11,516\n Payments\n"
                + "Mastercard ••••7741 (Demo CC)\n COP 11,954 \n\n \n\n 11/11/26 1:45 PM\n Want to switch";
        assertThat(PARSERS.parse(body)).contains(new ParsedReceipt("UBER", "EXPENSE", new BigDecimal("11954.0000"),
                Instant.parse("2026-11-11T18:45:00Z"), "Uber", "7741"));
    }

    @Test
    void amountsReadBothSeparatorStyles() {
        assertThat(ReceiptParsers.amount("146,350.29")).isEqualByComparingTo("146350.29");
        assertThat(ReceiptParsers.amount("22.980")).isEqualByComparingTo("22980");
        assertThat(ReceiptParsers.amount("50.000,00")).isEqualByComparingTo("50000");
        assertThat(ReceiptParsers.amount("1.250.000")).isEqualByComparingTo("1250000");
        assertThat(ReceiptParsers.amount("3,000.00.")).isEqualByComparingTo("3000");
        assertThat(ReceiptParsers.amount("30,000")).isEqualByComparingTo("30000");
    }

    @Test
    void anUnknownTextIsNotGuessed() {
        assertThat(PARSERS.parse("Hola, tu extracto de octubre ya está disponible")).isEmpty();
    }

    @Test
    void theUserCodeAndGmailsConfirmationAreRead() {
        assertThat(ReceiptParsers.userCode(List.of("someone@gmail.com", "cofferapp1+ab12cd34@gmail.com"))).contains("ab12cd34");
        assertThat(ReceiptParsers.forwardingCode("Gmail Team <forwarding-noreply@google.com>",
                "(#123456789) Gmail Forwarding Confirmation - Receive Mail from someone@gmail.com")).contains("123456789");
        assertThat(ReceiptParsers.forwardingCode("alguien@gmail.com", "(#123456789) algo")).isEmpty();
    }
}
