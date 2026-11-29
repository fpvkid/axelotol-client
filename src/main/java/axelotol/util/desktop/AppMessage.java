package axelotol.util.desktop;

import org.w3c.dom.Element;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Locale;

public record AppMessage(App app, String sender, String body, String chat) {
    public enum App {
        DISCORD("Discord", "discord"), TELEGRAM("Telegram", "telegram");

        public final String title;
        public final String icon;

        App(String title, String icon) {
            this.title = title;
            this.icon = icon;
        }

        public static App from(String id) {
            if (id == null) return null;
            String name = id.toLowerCase(Locale.ROOT);
            if (name.contains("discord")) return DISCORD;
            if (name.contains("telegram") || name.startsWith("tdesktop.")) return TELEGRAM;
            return null;
        }
    }

    public static AppMessage parse(String appId, byte[] payload) {
        App app = App.from(appId);
        if (app == null || payload == null || payload.length == 0 || payload.length > 65536) return null;
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            var document = builder.parse(new ByteArrayInputStream(payload));
            if (!"toast".equals(document.getDocumentElement().getTagName())) return null;
            var bindings = document.getElementsByTagName("binding");
            if (bindings.getLength() == 0) return null;
            var nodes = ((Element) bindings.item(0)).getElementsByTagName("text");
            var lines = new ArrayList<String>(3);
            for (int i = 0; i < nodes.getLength() && lines.size() < 4; i++) {
                Element node = (Element) nodes.item(i);
                if ("attribution".equals(node.getAttribute("placement"))) continue;
                String line = clean(node.getTextContent(), 320);
                if (!line.isBlank()) lines.add(line);
            }
            if (lines.isEmpty()) return null;
            if (lines.size() > 1 && lines.getFirst().equalsIgnoreCase(app.title)) lines.removeFirst();
            String sender = lines.getFirst(), chat = "", body = "";
            if (lines.size() >= 3) {
                chat = sender;
                sender = lines.get(1);
                body = String.join(" ", lines.subList(2, lines.size()));
            } else if (lines.size() == 2) {
                body = lines.get(1);
            } else {
                body = sender;
                sender = app.title;
            }
            return new AppMessage(app, clean(sender, 80), clean(body, 240), clean(chat, 80));
        } catch (Exception ignored) {
            return null;
        }
    }

    static String clean(String value, int limit) {
        StringBuilder text = new StringBuilder();
        boolean space = false;
        int count = 0;
        for (int i = 0; i < value.length() && count < limit; ) {
            int point = value.codePointAt(i);
            i += Character.charCount(point);
            if (Character.isWhitespace(point) || Character.isSpaceChar(point)) {
                space = !text.isEmpty();
                continue;
            }
            if (Character.isISOControl(point) || point == 0xA7 || point >= 0x202A && point <= 0x202E
                    || point >= 0x2066 && point <= 0x2069) continue;
            if (space) text.append(' ');
            text.appendCodePoint(point);
            space = false;
            count++;
        }
        return text.toString();
    }
}
