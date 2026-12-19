package com.example.springapp.pdf;

import com.example.springapp.service.CustomerStatement;
import com.example.springapp.service.CustomerStatement.AccountSection;
import com.example.springapp.service.CustomerStatement.Line;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;

/**
 * Renders a {@link CustomerStatement} as an A4 PDF: a branded header, the customer and period,
 * a summary of all accounts, then one table per account with opening and closing balance.
 * Tables continue across pages with their header repeated; every page gets a "Page x of y" footer.
 * <p>
 * Uses the built-in Helvetica fonts, so nothing has to be installed in the container. They only
 * cover Latin-1 (WinAnsi); any other character in a description is printed as "?".
 */
@Component
public class StatementPdfRenderer {

    public byte[] render(CustomerStatement statement) {
        try (PDDocument doc = new PDDocument()) {
            new Writer(doc, statement).write();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not render statement PDF", e);
        }
    }

    // ---- look ----

    private static final Color NAVY = new Color(0x1B, 0x2A, 0x47);
    private static final Color ACCENT = new Color(0x2F, 0x80, 0xED);
    private static final Color INK = new Color(0x1F, 0x29, 0x37);
    private static final Color MUTED = new Color(0x6B, 0x72, 0x80);
    private static final Color ON_NAVY_MUTED = new Color(0xB8, 0xC4, 0xD9);
    private static final Color STRIPE = new Color(0xF5, 0xF7, 0xFA);
    private static final Color PANEL = new Color(0xEE, 0xF2, 0xF8);
    private static final Color RULE = new Color(0xDD, 0xE2, 0xEA);
    private static final Color CREDIT = new Color(0x15, 0x80, 0x3D);
    private static final Color DEBIT = new Color(0xB9, 0x1C, 0x1C);

    private static final PDRectangle PAGE = PDRectangle.A4;
    private static final float MARGIN = 48;
    private static final float LEFT = MARGIN;
    private static final float RIGHT = PAGE.getWidth() - MARGIN;
    private static final float WIDTH = RIGHT - LEFT;
    private static final float BOTTOM = MARGIN + 28; // space reserved for the footer
    private static final float CELL_PAD = 6;
    private static final float ROW_H = 18;

    /** Transaction table: date | description | type | amount | balance. */
    private static final float[] TX_COLS = {100, 0, 68, 80, 82};
    /** Summary table: account | type | opening | money in | money out | closing. */
    private static final float[] SUM_COLS = {0, 84, 78, 78, 78, 84};

    static {
        fill(TX_COLS);
        fill(SUM_COLS);
    }

    /** The single 0 entry takes whatever width the others leave. */
    private static void fill(float[] cols) {
        float used = 0;
        int flex = -1;
        for (int i = 0; i < cols.length; i++) {
            if (cols[i] == 0) flex = i;
            used += cols[i];
        }
        cols[flex] = WIDTH - used;
    }

    /** Holds the state of one rendering: the current page and how far down it we are. */
    private static final class Writer {

        // PDFBox font objects cache glyph data and are not thread-safe, so each rendering gets its own
        private final PDFont regular = new PDType1Font(FontName.HELVETICA);
        private final PDFont bold = new PDType1Font(FontName.HELVETICA_BOLD);
        private final PDFont italic = new PDType1Font(FontName.HELVETICA_OBLIQUE);
        private final PDDocument doc;
        private final CustomerStatement st;
        private final DecimalFormat money = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        private final DateTimeFormatter day = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
        private final DateTimeFormatter dayTime;
        private PDPageContentStream cs;
        private float y;

        Writer(PDDocument doc, CustomerStatement st) {
            this.doc = doc;
            this.st = st;
            this.dayTime = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH).withZone(st.zone());
        }

        void write() throws IOException {
            metadata();
            newPage(true);
            customerBlock();
            summary();
            for (AccountSection account : st.accounts()) {
                accountSection(account);
            }
            cs.close();
            footers();
        }

        private void metadata() {
            PDDocumentInformation info = doc.getDocumentInformation();
            info.setTitle("Account statement " + st.from() + " to " + st.to() + " - " + st.customerName());
            info.setAuthor("Bank App");
            info.setCreator("Bank App statement service");
            info.setCreationDate(GregorianCalendar.from(st.generatedAt().atZone(st.zone())));
        }

        // ---- page structure ----

        private void newPage(boolean first) throws IOException {
            if (cs != null) cs.close();
            PDPage page = new PDPage(PAGE);
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            float top = PAGE.getHeight();
            if (first) {
                float h = 92;
                rect(0, top - h, PAGE.getWidth(), h, NAVY);
                rect(0, top - h, PAGE.getWidth(), 3, ACCENT);
                text(bold, 20, Color.WHITE, LEFT, top - 46, "Bank App");
                text(regular, 9, ON_NAVY_MUTED, LEFT, top - 62, "Personal banking");
                textRight(bold, 15, Color.WHITE, RIGHT, top - 44, "Account Statement");
                textRight(regular, 9, ON_NAVY_MUTED, RIGHT, top - 60,
                        day.format(st.from()) + "  -  " + day.format(st.to()));
                y = top - h - 34;
            } else {
                float h = 38;
                rect(0, top - h, PAGE.getWidth(), h, NAVY);
                rect(0, top - h, PAGE.getWidth(), 2, ACCENT);
                text(bold, 11, Color.WHITE, LEFT, top - 24, "Bank App");
                textRight(regular, 9, ON_NAVY_MUTED, RIGHT, top - 24,
                        "Account Statement  \u00B7  " + st.customerName());
                y = top - h - 28;
            }
        }

        /** Starts a new page if fewer than {@code height} points are left. Returns true if it did. */
        private boolean ensure(float height) throws IOException {
            if (y - height >= BOTTOM) return false;
            newPage(false);
            return true;
        }

        private void footers() throws IOException {
            int total = doc.getNumberOfPages();
            for (int i = 0; i < total; i++) {
                try (PDPageContentStream f = new PDPageContentStream(doc, doc.getPage(i), AppendMode.APPEND, true, true)) {
                    cs = f;
                    hline(LEFT, RIGHT, MARGIN + 14, RULE, 0.6f);
                    text(regular, 7.5f, MUTED, LEFT, MARGIN,
                            "Generated " + dayTime.format(st.generatedAt()) + " " + zoneLabel()
                                    + "  \u00B7  Customer #" + st.customerId()
                                    + "  \u00B7  This statement is produced electronically and needs no signature.");
                    textRight(bold, 7.5f, MUTED, RIGHT, MARGIN, "Page " + (i + 1) + " of " + total);
                }
            }
        }

        // ---- content blocks ----

        private void customerBlock() throws IOException {
            float top = y;
            label(LEFT, top, "STATEMENT FOR");
            text(bold, 15, INK, LEFT, top - 20, st.customerName());
            text(regular, 9.5f, MUTED, LEFT, top - 35, st.email());
            text(regular, 9.5f, MUTED, LEFT, top - 49, "Customer #" + st.customerId());

            float col = LEFT + WIDTH * 0.62f;
            label(col, top, "STATEMENT PERIOD");
            text(bold, 10, INK, col, top - 17, day.format(st.from()) + "  -  " + day.format(st.to()));
            label(col, top - 36, "ACCOUNTS");
            text(bold, 10, INK, col, top - 53, String.valueOf(st.accounts().size()));

            y = top - 80;
        }

        private void summary() throws IOException {
            sectionTitle("Summary");
            if (st.accounts().isEmpty()) {
                text(italic, 9, MUTED, LEFT + CELL_PAD, y - 12, "This customer has no accounts yet.");
                y -= 34;
                return;
            }
            headerRow(SUM_COLS, new String[]{"ACCOUNT", "TYPE", "OPENING", "MONEY IN", "MONEY OUT", "CLOSING"},
                    new boolean[]{false, false, true, true, true, true});
            int i = 0;
            for (AccountSection a : st.accounts()) {
                if (ensure(ROW_H)) {
                    headerRow(SUM_COLS, new String[]{"ACCOUNT", "TYPE", "OPENING", "MONEY IN", "MONEY OUT", "CLOSING"},
                            new boolean[]{false, false, true, true, true, true});
                }
                if (i++ % 2 == 1) rect(LEFT, y - ROW_H, WIDTH, ROW_H, STRIPE);
                float base = y - 12.5f;
                float x = LEFT;
                cell(bold, 8.5f, INK, x, SUM_COLS[0], base, groupDigits(a.accountNumber()), false);
                x += SUM_COLS[0];
                cell(regular, 8.5f, INK, x, SUM_COLS[1], base, title(a.type().name()) + "  " + a.currency(), false);
                x += SUM_COLS[1];
                cell(regular, 8.5f, INK, x, SUM_COLS[2], base, money.format(a.openingBalance()), true);
                x += SUM_COLS[2];
                cell(regular, 8.5f, a.moneyIn().signum() == 0 ? MUTED : CREDIT, x, SUM_COLS[3], base, signed(a.moneyIn(), "+"), true);
                x += SUM_COLS[3];
                cell(regular, 8.5f, a.moneyOut().signum() == 0 ? MUTED : DEBIT, x, SUM_COLS[4], base, signed(a.moneyOut(), "-"), true);
                x += SUM_COLS[4];
                cell(bold, 8.5f, INK, x, SUM_COLS[5], base, money.format(a.closingBalance()), true);
                y -= ROW_H;
            }
            hline(LEFT, RIGHT, y, RULE, 0.8f);
            y -= 30;
        }

        private void accountSection(AccountSection a) throws IOException {
            // keep the heading together with the table header and the first rows
            ensure(32 + ROW_H * 4);
            accountHeading(a, false);
            txHeader();

            // opening balance
            ensure(ROW_H);
            balanceRow("Opening balance", a.openingBalance(), a.currency(), false);

            int i = 0;
            for (Line line : a.lines()) {
                if (ensure(ROW_H)) {
                    accountHeading(a, true);
                    txHeader();
                }
                if (i++ % 2 == 0) rect(LEFT, y - ROW_H, WIDTH, ROW_H, STRIPE);
                float base = y - 12.5f;
                float x = LEFT;
                cell(regular, 8.5f, MUTED, x, TX_COLS[0], base, dayTime.format(line.at()), false);
                x += TX_COLS[0];
                String desc = line.description() == null || line.description().isBlank() ? "-" : line.description();
                cell(regular, 8.5f, INK, x, TX_COLS[1], base, desc, false);
                x += TX_COLS[1];
                cell(regular, 8.5f, MUTED, x, TX_COLS[2], base, title(line.type().name()), false);
                x += TX_COLS[2];
                cell(bold, 8.5f, line.isCredit() ? CREDIT : DEBIT, x, TX_COLS[3], base,
                        (line.isCredit() ? "+" : "-") + money.format(line.amount()), true);
                x += TX_COLS[3];
                cell(regular, 8.5f, INK, x, TX_COLS[4], base, money.format(line.balanceAfter()), true);
                y -= ROW_H;
            }

            if (a.lines().isEmpty()) {
                ensure(ROW_H);
                text(italic, 8.5f, MUTED, LEFT + CELL_PAD, y - 12.5f, "No transactions in this period.");
                y -= ROW_H;
            }

            ensure(ROW_H + 4);
            hline(LEFT, RIGHT, y, INK, 0.8f);
            balanceRow("Closing balance", a.closingBalance(), a.currency(), true);
            y -= 26;
        }

        private void accountHeading(AccountSection a, boolean continued) throws IOException {
            float h = 28;
            rect(LEFT, y - h, WIDTH, h, PANEL);
            rect(LEFT, y - h, 3, h, ACCENT);
            String name = title(a.type().name()) + " account  \u00B7  " + groupDigits(a.accountNumber());
            text(bold, 10.5f, INK, LEFT + 12, y - 17.5f, name + (continued ? "  (continued)" : ""));
            String status = a.currency() + "  \u00B7  " + title(a.status().name());
            textRight(regular, 9, MUTED, RIGHT - 10, y - 17.5f, status);
            y -= h + 4;
        }

        private void txHeader() throws IOException {
            headerRow(TX_COLS, new String[]{"DATE", "DESCRIPTION", "TYPE", "AMOUNT", "BALANCE"},
                    new boolean[]{false, false, false, true, true});
        }

        private void balanceRow(String caption, BigDecimal amount, String currency, boolean strong) throws IOException {
            float base = y - 12.5f;
            PDFont font = strong ? bold : italic;
            text(font, 8.5f, strong ? INK : MUTED, LEFT + CELL_PAD, base, caption);
            textRight(strong ? bold : regular, strong ? 9.5f : 8.5f, strong ? INK : MUTED,
                    RIGHT - CELL_PAD, base, money.format(amount) + " " + currency);
            y -= ROW_H;
        }

        private void sectionTitle(String title) throws IOException {
            ensure(60);
            text(bold, 12, INK, LEFT, y - 10, title);
            y -= 20;
        }

        private void headerRow(float[] cols, String[] names, boolean[] rightAligned) throws IOException {
            float h = 20;
            float base = y - 13;
            float x = LEFT;
            for (int c = 0; c < cols.length; c++) {
                cell(bold, 7, MUTED, x, cols[c], base, names[c], rightAligned[c]);
                x += cols[c];
            }
            hline(LEFT, RIGHT, y - h, INK, 0.8f);
            y -= h;
        }

        private void label(float x, float top, String s) throws IOException {
            text(bold, 7, MUTED, x, top, s);
        }

        // ---- drawing primitives ----

        private void cell(PDFont font, float size, Color color, float x, float width, float baseline,
                          String s, boolean alignRight) throws IOException {
            String fitted = fit(font, size, clean(regular, s), width - 2 * CELL_PAD);
            if (alignRight) {
                textRight(font, size, color, x + width - CELL_PAD, baseline, fitted);
            } else {
                text(font, size, color, x + CELL_PAD, baseline, fitted);
            }
        }

        private void text(PDFont font, float size, Color color, float x, float baseline, String s) throws IOException {
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(color);
            cs.newLineAtOffset(x, baseline);
            cs.showText(clean(regular, s));
            cs.endText();
        }

        private void textRight(PDFont font, float size, Color color, float right, float baseline, String s)
                throws IOException {
            String c = clean(regular, s);
            text(font, size, color, right - width(font, size, c), baseline, c);
        }

        private void rect(float x, float y, float w, float h, Color color) throws IOException {
            cs.setNonStrokingColor(color);
            cs.addRect(x, y, w, h);
            cs.fill();
        }

        private void hline(float x1, float x2, float y, Color color, float thickness) throws IOException {
            cs.setStrokingColor(color);
            cs.setLineWidth(thickness);
            cs.moveTo(x1, y);
            cs.lineTo(x2, y);
            cs.stroke();
        }

        /** "+12.00" / "-12.00", but a plain "0.00" when nothing moved. */
        private String signed(BigDecimal amount, String sign) {
            return amount.signum() == 0 ? money.format(amount) : sign + money.format(amount);
        }

        private String zoneLabel() {
            return st.zone().getId().equals("Z") ? "UTC" : st.zone().getId();
        }
    }

    // ---- text helpers ----

    static float width(PDFont font, float size, String s) throws IOException {
        return font.getStringWidth(s) / 1000f * size;
    }

    /** Shortens {@code s} with an ellipsis so it fits into {@code maxWidth}. */
    static String fit(PDFont font, float size, String s, float maxWidth) throws IOException {
        if (width(font, size, s) <= maxWidth) return s;
        String ellipsis = "\u2026";
        int end = s.length();
        while (end > 0 && width(font, size, s.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return s.substring(0, end).stripTrailing() + ellipsis;
    }

    /**
     * Makes text safe for the standard fonts: line breaks and tabs become spaces, and characters
     * outside WinAnsi (e.g. emoji, CJK) become "?" instead of failing the whole document.
     */
    static String clean(PDFont font, String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> {
            if (Character.isISOControl(cp) || Character.isWhitespace(cp)) {
                b.append(' ');
                return;
            }
            String ch = Character.toString(cp);
            try {
                font.encode(ch);
                b.append(ch);
            } catch (IllegalArgumentException | IOException e) {
                b.append('?');
            }
        });
        return b.toString().replaceAll(" {2,}", "  ").strip();
    }

    /** CHECKING -> Checking, TRANSFER_OUT -> Transfer out. */
    static String title(String enumName) {
        String s = enumName.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** 1234567890 -> 1234 5678 90, easier to read and compare. */
    static String groupDigits(String accountNumber) {
        return accountNumber.replaceAll("(.{4})(?=.)", "$1 ");
    }
}
