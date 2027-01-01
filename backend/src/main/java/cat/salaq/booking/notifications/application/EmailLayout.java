package cat.salaq.booking.notifications.application;

import java.util.Locale;

/**
 * The look of every e-mail, in the colours of the web: taupe header with the name, a cream card, and
 * the date and time set apart in a gold-edged block so they are the first thing the eye finds. Tables
 * and inline styles only, because mail clients ignore almost everything else.
 */
final class EmailLayout {

    private static final String BG = "#f3ece1";
    private static final String SURFACE = "#fbf8f2";
    private static final String TEXT = "#3b2e28";
    private static final String MUTED = "#6b5a51";
    private static final String BORDER = "#dccfbf";
    private static final String SOFT = "#eadfd1";
    private static final String DEEP = "#5e4638";
    private static final String CREAM = "#f3ead8";
    private static final String GOLD = "#b8935a";
    private static final String FONT = "'Helvetica Neue',Helvetica,Arial,sans-serif";

    private EmailLayout() {}

    /** One language's heading and paragraph. */
    record Words(String heading, String text) {}

    /** The date and time, already formatted in both languages; {@code more} is e.g. "and 3 more sessions". */
    record When(String dayCa, String dayEs, String time, String moreCa, String moreEs) {}

    record Action(String url, String labelCa, String labelEs) {}

    record Content(
            String subject,
            String name,
            String activity,
            When when,
            Words ca,
            Words es,
            Action action,
            String noteTitle,
            String note) {}

    static String render(Content c) {
        var html = new StringBuilder(4096);
        html.append("<!DOCTYPE html><html lang=\"ca\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>").append(esc(c.subject())).append("</title></head>")
                .append("<body style=\"margin:0;padding:0;background:").append(BG).append(";\">")
                // Preview text shown next to the subject in the inbox.
                .append("<div style=\"display:none;max-height:0;overflow:hidden;opacity:0;\">")
                .append(esc(c.ca().heading())).append(" · ").append(esc(c.es().heading())).append("</div>")
                .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" bgcolor=\"").append(BG)
                .append("\"><tr><td align=\"center\" style=\"padding:28px 12px;\">")
                .append("<table role=\"presentation\" width=\"560\" cellpadding=\"0\" cellspacing=\"0\" style=\"width:100%;max-width:560px;\">");

        // Header: the name of the place, spaced out like on the web.
        html.append("<tr><td align=\"center\" bgcolor=\"").append(DEEP).append("\" style=\"padding:22px 24px;border-radius:6px 6px 0 0;")
                .append("border-bottom:3px solid ").append(GOLD).append(";font-family:").append(FONT).append(";")
                .append("font-size:20px;font-weight:700;letter-spacing:6px;text-transform:uppercase;color:").append(CREAM).append(";\">")
                .append("Sala Q</td></tr>");

        html.append("<tr><td bgcolor=\"").append(SURFACE).append("\" style=\"padding:32px 32px 28px;border:1px solid ").append(BORDER)
                .append(";border-top:0;border-radius:0 0 6px 6px;font-family:").append(FONT).append(";color:").append(TEXT)
                .append(";font-size:16px;line-height:1.55;\">");

        html.append("<p style=\"margin:0 0 6px;color:").append(MUTED).append(";\">Hola ").append(esc(c.name())).append(",</p>");
        if (c.activity() != null) {
            html.append("<h1 style=\"margin:0 0 20px;font-size:24px;line-height:1.25;font-weight:700;color:").append(DEEP).append(";\">")
                    .append(esc(c.activity())).append("</h1>");
        }
        if (c.when() != null) {
            appendWhen(html, c.when());
        }

        appendLanguage(html, c.ca(), false);
        if (c.action() != null) {
            appendButton(html, c.action());
        }
        html.append("<hr style=\"border:0;border-top:1px solid ").append(BORDER).append(";margin:28px 0 24px;\">");
        appendLanguage(html, c.es(), true);

        if (c.note() != null && !c.note().isBlank()) {
            html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin-top:24px;\"><tr>")
                    .append("<td style=\"padding:14px 16px;background:").append(SOFT).append(";border-radius:4px;font-size:15px;\">")
                    .append("<strong style=\"display:block;margin-bottom:4px;color:").append(DEEP).append(";\">")
                    .append(esc(c.noteTitle())).append("</strong>")
                    .append(esc(c.note()).replace("\n", "<br>"))
                    .append("</td></tr></table>");
        }

        html.append("</td></tr>")
                .append("<tr><td align=\"center\" style=\"padding:18px 12px 0;font-family:").append(FONT).append(";font-size:12px;color:")
                .append(MUTED).append(";\">Sala Q · Acqua<br>Missatge automàtic · Mensaje automático</td></tr>")
                .append("</table></td></tr></table></body></html>");
        return html.toString();
    }

    /** The date and time: the largest thing in the message, with the Spanish line quieter below. */
    private static void appendWhen(StringBuilder html, When when) {
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:0 0 24px;\"><tr>")
                .append("<td bgcolor=\"").append(SOFT).append("\" style=\"padding:16px 20px;border-left:4px solid ").append(GOLD)
                .append(";border-radius:0 4px 4px 0;\">")
                .append("<div style=\"font-size:13px;letter-spacing:2px;text-transform:uppercase;color:").append(MUTED).append(";\">")
                .append("Data i hora · Fecha y hora</div>")
                .append("<div style=\"margin-top:4px;font-size:22px;font-weight:700;color:").append(DEEP).append(";\">")
                .append(esc(capitalise(when.dayCa()))).append(" · ").append(esc(when.time())).append("</div>")
                .append("<div style=\"margin-top:2px;font-size:14px;color:").append(MUTED).append(";\">")
                .append(esc(capitalise(when.dayEs()))).append(" · ").append(esc(when.time())).append("</div>");
        if (when.moreCa() != null) {
            html.append("<div style=\"margin-top:6px;font-size:14px;color:").append(TEXT).append(";\">")
                    .append(esc(when.moreCa())).append(" · ").append(esc(when.moreEs())).append("</div>");
        }
        html.append("</td></tr></table>");
    }

    private static void appendLanguage(StringBuilder html, Words words, boolean muted) {
        html.append("<h2 style=\"margin:0 0 6px;font-size:17px;line-height:1.3;color:").append(DEEP).append(";\">")
                .append(esc(words.heading())).append("</h2>")
                .append("<p style=\"margin:0;color:").append(muted ? MUTED : TEXT).append(";\">")
                .append(esc(words.text()).replace("\n", "<br>")).append("</p>");
    }

    private static void appendButton(StringBuilder html, Action action) {
        var url = esc(action.url());
        html.append("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:22px 0 4px;\"><tr>")
                .append("<td bgcolor=\"").append(DEEP).append("\" style=\"border-radius:4px;\">")
                .append("<a href=\"").append(url).append("\" style=\"display:inline-block;padding:13px 26px;font-family:").append(FONT)
                .append(";font-size:14px;font-weight:700;letter-spacing:1.5px;text-transform:uppercase;text-decoration:none;color:")
                .append(CREAM).append(";\">").append(esc(action.labelCa()))
                .append("<span style=\"display:block;margin-top:2px;font-size:11px;font-weight:400;letter-spacing:1px;opacity:.85;\">")
                .append(esc(action.labelEs())).append("</span></a></td></tr></table>")
                .append("<p style=\"margin:8px 0 0;font-size:12px;color:").append(MUTED).append(";word-break:break-all;\">")
                .append(url).append("</p>");
    }

    private static String capitalise(String text) {
        return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    static String esc(String text) {
        if (text == null) {
            return "";
        }
        var out = new StringBuilder(text.length() + 16);
        for (char ch : text.toCharArray()) {
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(ch);
            }
        }
        return out.toString();
    }
}
