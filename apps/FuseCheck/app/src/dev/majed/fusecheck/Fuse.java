package dev.majed.fusecheck;

import java.util.Locale;

/** A snapshot of software-reported values, never a hardware attestation. */
final class Fuse {
    enum Bit {
        NONE, ZERO, ONE, INVALID, CONFLICT;

        static Bit parse(String text) {
            if (text == null) return NONE;
            String s = text.trim().toLowerCase(Locale.ROOT);
            if (s.isEmpty()) return NONE;
            if (s.length() > 16) return INVALID;
            if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
                s = s.substring(1, s.length()-1);
            }
            if (s.matches("(?:0x)?0+")) return ZERO;
            if (s.matches("(?:0x)?0*1")) return ONE;
            return INVALID;
        }
        boolean known() { return this == ZERO || this == ONE; }
        String hex() { return this == ZERO ? "0x0" : this == ONE ? "0x1" : "—"; }
    }

    static final class Evidence {
        boolean zero, one, malformed;
        void add(Bit b) {
            zero |= b == Bit.ZERO || b == Bit.CONFLICT;
            one  |= b == Bit.ONE  || b == Bit.CONFLICT;
            malformed |= b == Bit.INVALID;
        }
        Bit conclusion() {
            if (zero && one) return Bit.CONFLICT;
            if (malformed) return Bit.INVALID;
            if (zero) return Bit.ZERO;
            if (one) return Bit.ONE;
            return Bit.NONE;
        }
    }

    enum Access { SKIPPED, SUCCESS, NO_TOOL, DENIED, TIMED_OUT, ERROR }

    static final class Batch {
        final Access access;
        private final Bit[] readings;
        private Batch(Access a, Bit... bits) {
            access = a;
            readings = bits.clone();
        }
        static Batch stopped(Access reason) {
            if (reason == Access.SUCCESS) throw new IllegalArgumentException();
            return new Batch(reason);
        }
        Bit get(int i) {
            return i < 0 || i >= readings.length ? Bit.NONE : readings[i];
        }
        int validCount() {
            int n=0;
            for (Bit b : readings) if (b.known()) n++;
            return n;
        }
        private static Bit section(String body, boolean bootArgument) {
            Evidence e = new Evidence();
            for (String line : body.split("\n")) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (bootArgument) {
                    int split = line.indexOf('=');
                    if (split < 0 || !line.substring(0, split).trim().equals("androidboot.warranty_bit")) {
                        e.add(Bit.INVALID);
                        continue;
                    }
                    line = line.substring(split + 1).trim();
                    if (line.isEmpty()) e.add(Bit.INVALID);
                }
                e.add(Bit.parse(line));
            }
            return e.conclusion();
        }

        // Only accept complete frames in the expected order. Never retain the raw output.
        static Batch decode(String data, boolean root) {
            if (data == null || data.length() > 4096) return stopped(Access.ERROR);
            data = "\n" + data.replace("\r\n", "\n");
            String[] tags = root
                    ? new String[]{"@KF1-root","@KF2","@KF3","@KF4","@KF-end"}
                    : new String[]{"@KF1-basic","@KF2","@KF-end"};
            int p = data.indexOf("\n" + tags[0] + "\n");
            if (p < 0) return stopped(Access.ERROR);
            p += tags[0].length()+1;
            Bit[] values = new Bit[tags.length-1];
            for (int n=0; n<values.length; n++) {
                int next = data.indexOf("\n"+tags[n+1]+"\n", p);
                if (next < 0) return stopped(Access.ERROR);
                values[n] = section(data.substring(p, next), n>=2);
                p = next + tags[n+1].length() + 1;
            }
            if (!data.substring(p).trim().isEmpty()) return stopped(Access.ERROR);
            return new Batch(Access.SUCCESS, values);
        }
    }

    final Batch basic, root;
    final Bit overall;
    final int valid;
    final long checkedAt;
    Fuse(Batch normal, Batch privileged) {
        basic = normal;
        root = privileged;
        Evidence e = new Evidence();
        for (int n=0; n<4; n++) {
            e.add(basic.get(n));
            e.add(root.get(n));
        }
        overall = e.conclusion();
        valid = basic.validCount()+root.validCount();
        checkedAt = System.currentTimeMillis();
    }
}
