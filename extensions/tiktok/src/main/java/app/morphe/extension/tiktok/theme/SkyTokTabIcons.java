/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Exact Material Symbols (Rounded) paths from SkyTok's CLDTabGlyphs.h
 * (Apache License 2.0, Google; 960x960 box with top at y = -960).
 */
package app.morphe.extension.tiktok.theme;

import android.graphics.Matrix;
import android.graphics.Path;

import java.util.HashMap;
import java.util.Map;

/**
 * Lightweight SVG path parser for SkyTok's {@code CLDTabGlyphs.h} icon data.
 * Supports {@code M/L/H/V/Q/T/C/S/Z} (both absolute and relative).
 */
public final class SkyTokTabIcons {

    public static final int ROLE_HOME = 0;
    public static final int ROLE_FRIENDS = 1;
    public static final int ROLE_INBOX = 2;
    public static final int ROLE_PROFILE = 3;
    public static final int ROLE_PLUS = 4;

    private static final String HOME_ON =
            "M160-200v-360q0-19 8.5-36t23.5-28l240-180q21-16 48-16t48 16l240 180q15 11 23.5 28t8.5 36v360q0 33-23.5 56.5T720-120H600q-17 0-28.5-11.5T560-160v-200q0-17-11.5-28.5T520-400h-80q-17 0-28.5 11.5T400-360v200q0 17-11.5 28.5T360-120H240q-33 0-56.5-23.5T160-200Z";
    private static final String HOME_OFF =
            "M240-200h120v-200q0-17 11.5-28.5T400-440h160q17 0 28.5 11.5T600-400v200h120v-360L480-740 240-560v360Zm-80 0v-360q0-19 8.5-36t23.5-28l240-180q21-16 48-16t48 16l240 180q15 11 23.5 28t8.5 36v360q0 33-23.5 56.5T720-120H560q-17 0-28.5-11.5T520-160v-200h-80v200q0 17-11.5 28.5T400-120H240q-33 0-56.5-23.5T160-200Zm320-270Z";
    private static final String FRIENDS_ON =
            "M40-272q0-34 17.5-62.5T104-378q62-31 126-46.5T360-440q66 0 130 15.5T616-378q29 15 46.5 43.5T680-272v32q0 33-23.5 56.5T600-160H120q-33 0-56.5-23.5T40-240v-32Zm698 112q11-18 16.5-38.5T760-240v-40q0-44-24.5-84.5T666-434q51 6 96 20.5t84 35.5q36 20 55 44.5t19 53.5v40q0 33-23.5 56.5T840-160H738ZM360-480q-66 0-113-47t-47-113q0-66 47-113t113-47q66 0 113 47t47 113q0 66-47 113t-113 47Zm400-160q0 66-47 113t-113 47q-11 0-28-2.5t-28-5.5q27-32 41.5-71t14.5-81q0-42-14.5-81T544-792q14-5 28-6.5t28-1.5q66 0 113 47t47 113Z";
    private static final String FRIENDS_OFF =
            "M40-272q0-34 17.5-62.5T104-378q62-31 126-46.5T360-440q66 0 130 15.5T616-378q29 15 46.5 43.5T680-272v32q0 33-23.5 56.5T600-160H120q-33 0-56.5-23.5T40-240v-32Zm800 112H738q11-18 16.5-38.5T760-240v-40q0-44-24.5-84.5T666-434q51 6 96 20.5t84 35.5q36 20 55 44.5t19 53.5v40q0 33-23.5 56.5T840-160ZM360-480q-66 0-113-47t-47-113q0-66 47-113t113-47q66 0 113 47t47 113q0 66-47 113t-113 47Zm400-160q0 66-47 113t-113 47q-11 0-28-2.5t-28-5.5q27-32 41.5-71t14.5-81q0-42-14.5-81T544-792q14-5 28-6.5t28-1.5q66 0 113 47t47 113ZM120-240h480v-32q0-11-5.5-20T580-306q-54-27-109-40.5T360-360q-56 0-111 13.5T140-306q-9 5-14.5 14t-5.5 20v32Zm240-320q33 0 56.5-23.5T440-640q0-33-23.5-56.5T360-720q-33 0-56.5 23.5T280-640q0 33 23.5 56.5T360-560Zm0 320Zm0-400Z";
    private static final String INBOX_ON =
            "M160-160q-33 0-56.5-23.5T80-240v-480q0-33 23.5-56.5T160-800h640q33 0 56.5 23.5T880-720v480q0 33-23.5 56.5T800-160H160Zm320-287q5 0 10.5-1.5T501-453l283-177q8-5 12-12.5t4-16.5q0-20-17-30t-35 1L480-520 212-688q-18-11-35-.5T160-659q0 10 4 17.5t12 11.5l283 177q5 3 10.5 4.5T480-447Z";
    private static final String INBOX_OFF =
            "M160-160q-33 0-56.5-23.5T80-240v-480q0-33 23.5-56.5T160-800h640q33 0 56.5 23.5T880-720v480q0 33-23.5 56.5T800-160H160Zm640-480L501-453q-5 3-10.5 4.5T480-447q-5 0-10.5-1.5T459-453L160-640v400h640v-400ZM480-520l320-200H160l320 200ZM160-640v10-59 1-32 32-.5 58.5-10 400-400Z";
    private static final String PROFILE_ON =
            "M480-480q-66 0-113-47t-47-113q0-66 47-113t113-47q66 0 113 47t47 113q0 66-47 113t-113 47ZM160-240v-32q0-34 17.5-62.5T224-378q62-31 126-46.5T480-440q66 0 130 15.5T736-378q29 15 46.5 43.5T800-272v32q0 33-23.5 56.5T720-160H240q-33 0-56.5-23.5T160-240Z";
    private static final String PROFILE_OFF =
            "M480-480q-66 0-113-47t-47-113q0-66 47-113t113-47q66 0 113 47t47 113q0 66-47 113t-113 47ZM160-240v-32q0-34 17.5-62.5T224-378q62-31 126-46.5T480-440q66 0 130 15.5T736-378q29 15 46.5 43.5T800-272v32q0 33-23.5 56.5T720-160H240q-33 0-56.5-23.5T160-240Zm80 0h480v-32q0-11-5.5-20T700-306q-54-27-109-40.5T480-360q-56 0-111 13.5T260-306q-9 5-14.5 14t-5.5 20v32Zm240-320q33 0 56.5-23.5T560-640q0-33-23.5-56.5T480-720q-33 0-56.5 23.5T400-640q0 33 23.5 56.5T480-560Zm0-80Zm0 400Z";
    private static final String PLUS_PATH =
            "M440-440H240q-17 0-28.5-11.5T200-480q0-17 11.5-28.5T240-520h200v-200q0-17 11.5-28.5T480-760q17 0 28.5 11.5T520-720v200h200q17 0 28.5 11.5T760-480q0 17-11.5 28.5T720-440H520v200q0 17-11.5 28.5T480-200q-17 0-28.5-11.5T440-240v-200Z";

    private static final Map<String, Path> CACHE = new HashMap<>();

    public static synchronized Path getScaled(int role, boolean filled, float sizePx) {
        String key = role + "_" + (filled ? "1" : "0");
        Path base = CACHE.get(key);
        if (base == null) {
            String d;
            switch (role) {
                case ROLE_HOME: d = filled ? HOME_ON : HOME_OFF; break;
                case ROLE_FRIENDS: d = filled ? FRIENDS_ON : FRIENDS_OFF; break;
                case ROLE_INBOX: d = filled ? INBOX_ON : INBOX_OFF; break;
                case ROLE_PROFILE: d = filled ? PROFILE_ON : PROFILE_OFF; break;
                default: d = PLUS_PATH; break;
            }
            base = parse(d);
            CACHE.put(key, base);
        }
        Path scaled = new Path(base);
        Matrix m = new Matrix();
        float s = sizePx / 960f;
        m.setScale(s, s);
        scaled.transform(m);
        return scaled;
    }

    private static Path parse(String d) {
        Path p = new Path();
        p.setFillType(Path.FillType.WINDING);
        int len = d.length();
        int[] idx = {0};
        char cmd = 0;
        char last = 0;
        float x = 0f, y = 0f, sx = 0f, sy = 0f, qx = 0f, qy = 0f, cx2 = 0f, cy2 = 0f;

        while (idx[0] < len) {
            skipSep(d, idx);
            if (idx[0] >= len) break;
            char ch = d.charAt(idx[0]);
            if ((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z')) {
                cmd = ch;
                idx[0]++;
            } else if (cmd == 0) {
                break;
            }
            boolean rel = cmd >= 'a';
            char C = rel ? (char) (cmd - 32) : cmd;
            if (C == 'Z') {
                p.close();
                x = sx;
                y = sy;
                last = 'Z';
                continue;
            }
            if (C == 'M' || C == 'L' || C == 'T') {
                Float a1 = nextNum(d, idx);
                Float a2 = nextNum(d, idx);
                if (a1 == null || a2 == null) break;
                if (rel) { a1 += x; a2 += y; }
                if (C == 'M') {
                    p.moveTo(a1, a2 + 960f);
                    sx = a1; sy = a2;
                    cmd = rel ? 'l' : 'L';
                } else if (C == 'L') {
                    p.lineTo(a1, a2 + 960f);
                } else {
                    if (last == 'Q' || last == 'T') { qx = 2f * x - qx; qy = 2f * y - qy; }
                    else { qx = x; qy = y; }
                    p.quadTo(qx, qy + 960f, a1, a2 + 960f);
                }
                x = a1; y = a2;
                last = C == 'M' ? 'L' : C;
            } else if (C == 'H' || C == 'V') {
                Float a1 = nextNum(d, idx);
                if (a1 == null) break;
                if (C == 'H') x = rel ? x + a1 : a1;
                else y = rel ? y + a1 : a1;
                p.lineTo(x, y + 960f);
                last = C;
            } else if (C == 'Q') {
                Float a1 = nextNum(d, idx), a2 = nextNum(d, idx);
                Float a3 = nextNum(d, idx), a4 = nextNum(d, idx);
                if (a1 == null || a2 == null || a3 == null || a4 == null) break;
                if (rel) { a1 += x; a2 += y; a3 += x; a4 += y; }
                p.quadTo(a1, a2 + 960f, a3, a4 + 960f);
                qx = a1; qy = a2; x = a3; y = a4; last = 'Q';
            } else if (C == 'C' || C == 'S') {
                Float a1 = 0f, a2 = 0f;
                if (C == 'C') {
                    a1 = nextNum(d, idx);
                    a2 = nextNum(d, idx);
                    if (a1 == null || a2 == null) break;
                }
                Float a3 = nextNum(d, idx), a4 = nextNum(d, idx);
                Float a5 = nextNum(d, idx), a6 = nextNum(d, idx);
                if (a3 == null || a4 == null || a5 == null || a6 == null) break;
                if (C == 'S') {
                    if (last == 'C' || last == 'S') { a1 = 2f * x - cx2; a2 = 2f * y - cy2; }
                    else { a1 = x; a2 = y; }
                    if (rel) { a3 += x; a4 += y; a5 += x; a6 += y; }
                } else if (rel) {
                    a1 += x; a2 += y; a3 += x; a4 += y; a5 += x; a6 += y;
                }
                p.cubicTo(a1, a2 + 960f, a3, a4 + 960f, a5, a6 + 960f);
                cx2 = a3; cy2 = a4; x = a5; y = a6; last = C;
            } else {
                idx[0]++;
            }
        }
        return p;
    }

    private static void skipSep(String d, int[] idx) {
        while (idx[0] < d.length()) {
            char c = d.charAt(idx[0]);
            if (c == ' ' || c == ',' || c == '\n' || c == '\r' || c == '\t') idx[0]++;
            else break;
        }
    }

    private static Float nextNum(String d, int[] idx) {
        skipSep(d, idx);
        int start = idx[0];
        int len = d.length();
        if (start >= len) return null;
        char first = d.charAt(start);
        if (first == '-' || first == '+') idx[0]++;
        boolean hasDot = false;
        boolean hasDigit = false;
        while (idx[0] < len) {
            char c = d.charAt(idx[0]);
            if (c >= '0' && c <= '9') { hasDigit = true; idx[0]++; }
            else if (c == '.' && !hasDot) { hasDot = true; idx[0]++; }
            else break;
        }
        if (!hasDigit) return null;
        try {
            return Float.parseFloat(d.substring(start, idx[0]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private SkyTokTabIcons() {
    }
}
