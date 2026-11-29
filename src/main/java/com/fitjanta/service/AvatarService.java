package com.fitjanta.service;

import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Builds avatar image URLs (DiceBear "avataaars" style) from the avatar
 * creator's choices. Every value is checked against a whitelist that was
 * verified against the DiceBear API, so only valid avatars are saved.
 */
@Service
public class AvatarService {

    private static final String BASE = "https://api.dicebear.com/9.x/avataaars/svg";

    public static final Map<String, List<String>> OPTIONS = new LinkedHashMap<>();

    static {
        OPTIONS.put("skinColor", List.of("ffdbb4", "edb98a", "f8d25c", "fd9841", "d08b5b", "ae5d29", "614335"));
        OPTIONS.put("top", List.of("shortFlat", "shortRound", "shortWaved", "shortCurly", "theCaesar", "theCaesarAndSidePart",
                "sides", "shavedSides", "fro", "froBand", "dreads01", "dreads02", "frizzle", "shaggy", "shaggyMullet",
                "curly", "curvy", "bob", "bun", "longButNotTooLong", "straight01", "straight02", "straightAndStrand",
                "bigHair", "miaWallace", "frida", "hijab", "turban", "hat", "winterHat1", "winterHat02"));
        OPTIONS.put("hairColor", List.of("2c1b18", "4a312c", "724133", "a55728", "b58143", "d6b370", "c93305", "e8e1e1", "ecdcbf", "f59797"));
        OPTIONS.put("facialHair", List.of("none", "beardLight", "beardMedium", "beardMajestic", "moustacheFancy", "moustacheMagnum"));
        OPTIONS.put("facialHairColor", List.of("2c1b18", "4a312c", "724133", "a55728", "b58143", "d6b370", "e8e1e1"));
        OPTIONS.put("eyes", List.of("default", "happy", "wink", "squint", "side", "surprised", "closed", "hearts"));
        OPTIONS.put("eyebrows", List.of("defaultNatural", "default", "flatNatural", "raisedExcitedNatural", "raisedExcited",
                "angryNatural", "upDownNatural", "frownNatural", "unibrowNatural", "sadConcernedNatural"));
        OPTIONS.put("mouth", List.of("smile", "default", "twinkle", "serious", "eating", "tongue", "concerned", "disbelief"));
        OPTIONS.put("accessories", List.of("none", "prescription01", "prescription02", "round", "sunglasses", "wayfarers", "kurt"));
        OPTIONS.put("clothing", List.of("hoodie", "shirtCrewNeck", "shirtVNeck", "shirtScoopNeck", "graphicShirt",
                "collarAndSweater", "blazerAndShirt", "blazerAndSweater", "overall"));
        OPTIONS.put("clothesColor", List.of("262e33", "3c4f5c", "929598", "e6e6e6", "ffffff", "25557c", "5199e4",
                "65c9ff", "a7ffc4", "ff5c5c", "ff488e", "ffafb9", "ffffb1"));
        OPTIONS.put("backgroundColor", List.of("d4af37", "1a1a1d", "2b2116", "3a2e1a", "5c1a1b", "1f3b2f", "1d2b45", "e9dcc0"));
    }

    public static Map<String, String> defaults() {
        Map<String, String> d = new LinkedHashMap<>();
        OPTIONS.forEach((k, v) -> d.put(k, v.get(0)));
        d.put("facialHair", "none");
        d.put("accessories", "none");
        return d;
    }

    /** Keeps only valid keys/values; anything unknown falls back to the default. */
    public Map<String, String> sanitize(Map<String, String> input) {
        Map<String, String> clean = defaults();
        if (input != null) {
            input.forEach((k, v) -> {
                List<String> allowed = OPTIONS.get(k);
                if (allowed != null && v != null && allowed.contains(v)) clean.put(k, v);
            });
        }
        return clean;
    }

    public String url(Map<String, String> c, long seed) {
        StringBuilder sb = new StringBuilder(BASE).append("?seed=fj").append(seed);
        add(sb, "skinColor", c.get("skinColor"));
        add(sb, "top", c.get("top"));
        add(sb, "hairColor", c.get("hairColor"));
        if ("none".equals(c.get("facialHair"))) {
            add(sb, "facialHairProbability", "0");
        } else {
            add(sb, "facialHair", c.get("facialHair"));
            add(sb, "facialHairColor", c.get("facialHairColor"));
            add(sb, "facialHairProbability", "100");
        }
        add(sb, "eyes", c.get("eyes"));
        add(sb, "eyebrows", c.get("eyebrows"));
        add(sb, "mouth", c.get("mouth"));
        if ("none".equals(c.get("accessories"))) {
            add(sb, "accessoriesProbability", "0");
        } else {
            add(sb, "accessories", c.get("accessories"));
            add(sb, "accessoriesProbability", "100");
        }
        add(sb, "clothing", c.get("clothing"));
        add(sb, "clothesColor", c.get("clothesColor"));
        add(sb, "backgroundColor", c.get("backgroundColor"));
        add(sb, "radius", "50");
        return sb.toString();
    }

    public String toJson(Map<String, String> c) {
        StringBuilder sb = new StringBuilder("{");
        c.forEach((k, v) -> {
            if (sb.length() > 1) sb.append(',');
            sb.append('"').append(k).append("\":\"").append(v).append('"');
        });
        return sb.append('}').toString();
    }

    public Map<String, String> fromJson(String json) {
        Map<String, String> m = new LinkedHashMap<>();
        if (json == null) return defaults();
        for (String part : json.replaceAll("[{}\"]", "").split(",")) {
            String[] kv = part.split(":", 2);
            if (kv.length == 2) m.put(kv[0].trim(), kv[1].trim());
        }
        return sanitize(m);
    }

    private static void add(StringBuilder sb, String key, String value) {
        sb.append('&').append(key).append('=').append(URLEncoder.encode(value, StandardCharsets.UTF_8));
    }
}
