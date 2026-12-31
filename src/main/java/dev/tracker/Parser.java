package dev.tracker;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns a server chat message into money spent or made. Edit the patterns if DonutSMP changes its text. */
public final class Parser {
    public record Result(double spent, double made) {}

    private static final String NAME = "\\.?\\w{1,16}";
    private static final String MONEY = "\\$\\s*([\\d,]+(?:\\.\\d+)?\\s*[KMBTkmbt]?)";
    private static final String END = "[.!]?";

    // group 1 = amount, group 2 (optional) = tax
    private static final Pattern[] SPENT = {
        Pattern.compile("You paid " + NAME + " " + MONEY + "(?: \\(\\+\\s*" + MONEY + " tax\\))?" + END),
        Pattern.compile("You bought .+ for " + MONEY + END),
    };
    private static final Pattern[] MADE = {
        Pattern.compile(NAME + " paid you " + MONEY + END),
        Pattern.compile("You were paid " + MONEY + " while you were away" + END),
        Pattern.compile(NAME + " bought your .+ for " + MONEY + END),
    };

    public static Result parse(String message) {
        String text = message.replaceAll("\u00a7.", "").trim();
        for (Pattern p : SPENT) {
            Matcher m = p.matcher(text);
            if (m.matches()) {
                double total = amount(m.group(1));
                if (m.groupCount() > 1 && m.group(2) != null) total += amount(m.group(2));
                return new Result(total, 0);
            }
        }
        for (Pattern p : MADE) {
            Matcher m = p.matcher(text);
            if (m.matches()) return new Result(0, amount(m.group(1)));
        }
        return null;
    }

    static double amount(String raw) {
        String s = raw.replace(",", "").replace(" ", "").toUpperCase();
        int unit = "KMBT".indexOf(s.charAt(s.length() - 1));
        if (unit >= 0) s = s.substring(0, s.length() - 1);
        return Double.parseDouble(s) * Math.pow(1000, unit + 1);
    }

    public static String format(double v) {
        String sign = v < 0 ? "-" : "";
        double a = Math.abs(v);
        String[] units = {"", "K", "M", "B", "T"};
        int i = 0;
        while (a >= 999.995 && i < units.length - 1) { a /= 1000; i++; }
        String n = String.format(java.util.Locale.US, "%.2f", a).replaceAll("\\.?0+$", "");
        return sign + "$" + n + units[i];
    }
}
