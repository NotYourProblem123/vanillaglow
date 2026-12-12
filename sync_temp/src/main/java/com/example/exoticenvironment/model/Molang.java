package com.example.exoticenvironment.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evaluator Molang mini: cukup untuk ekspresi animasi seperti
 * "math.sin(query.anim_time * 180 + 45) * 10". Dikompilasi sekali ke pohon lambda,
 * lalu dievaluasi murah tiap frame (tanpa alokasi).
 */
public final class Molang {
    private Molang() {}

    @FunctionalInterface
    public interface Expr {
        float eval(float animTime);
    }

    public static Expr constant(float v) {
        return t -> v;
    }

    public static Expr parse(String src) {
        try {
            Parser p = new Parser(src.toLowerCase(Locale.ROOT).replaceAll("\\s+", ""));
            Expr e = p.expr();
            if (p.pos != p.s.length()) return constant(0f);
            return e;
        } catch (RuntimeException ex) {
            return constant(0f);
        }
    }

    private static final class Parser {
        final String s;
        int pos;

        Parser(String s) {
            this.s = s;
        }

        Expr expr() {
            Expr l = term();
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == '+') {
                    pos++;
                    final Expr a = l, b = term();
                    l = t -> a.eval(t) + b.eval(t);
                } else if (c == '-') {
                    pos++;
                    final Expr a = l, b = term();
                    l = t -> a.eval(t) - b.eval(t);
                } else break;
            }
            return l;
        }

        Expr term() {
            Expr l = unary();
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == '*') {
                    pos++;
                    final Expr a = l, b = unary();
                    l = t -> a.eval(t) * b.eval(t);
                } else if (c == '/') {
                    pos++;
                    final Expr a = l, b = unary();
                    l = t -> {
                        float d = b.eval(t);
                        return d == 0f ? 0f : a.eval(t) / d;
                    };
                } else break;
            }
            return l;
        }

        Expr unary() {
            if (pos < s.length() && s.charAt(pos) == '-') {
                pos++;
                final Expr e = unary();
                return t -> -e.eval(t);
            }
            if (pos < s.length() && s.charAt(pos) == '+') {
                pos++;
                return unary();
            }
            return primary();
        }

        Expr primary() {
            char c = s.charAt(pos);
            if (c == '(') {
                pos++;
                Expr e = expr();
                expect(')');
                return e;
            }
            if (Character.isDigit(c) || c == '.') {
                int st = pos;
                while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
                return constant(Float.parseFloat(s.substring(st, pos)));
            }
            int st = pos;
            while (pos < s.length() && (Character.isLetterOrDigit(s.charAt(pos)) || s.charAt(pos) == '_' || s.charAt(pos) == '.')) pos++;
            if (st == pos) throw new IllegalStateException("token");
            String name = s.substring(st, pos);
            if (pos < s.length() && s.charAt(pos) == '(') {
                pos++;
                List<Expr> args = new ArrayList<>();
                if (s.charAt(pos) != ')') {
                    args.add(expr());
                    while (s.charAt(pos) == ',') {
                        pos++;
                        args.add(expr());
                    }
                }
                expect(')');
                return function(name, args);
            }
            return variable(name);
        }

        void expect(char c) {
            if (pos >= s.length() || s.charAt(pos) != c) throw new IllegalStateException("expected " + c);
            pos++;
        }

        static Expr variable(String name) {
            return switch (name) {
                case "query.anim_time", "query.life_time", "q.anim_time", "q.life_time" -> t -> t;
                case "math.pi" -> constant((float) Math.PI);
                default -> constant(0f);
            };
        }

        static Expr function(String name, List<Expr> a) {
            Expr x = a.isEmpty() ? constant(0f) : a.get(0);
            Expr y = a.size() > 1 ? a.get(1) : constant(0f);
            Expr z = a.size() > 2 ? a.get(2) : constant(0f);
            return switch (name) {
                case "math.sin" -> t -> (float) Math.sin(Math.toRadians(x.eval(t)));
                case "math.cos" -> t -> (float) Math.cos(Math.toRadians(x.eval(t)));
                case "math.abs" -> t -> Math.abs(x.eval(t));
                case "math.sqrt" -> t -> (float) Math.sqrt(Math.max(0f, x.eval(t)));
                case "math.floor" -> t -> (float) Math.floor(x.eval(t));
                case "math.min" -> t -> Math.min(x.eval(t), y.eval(t));
                case "math.max" -> t -> Math.max(x.eval(t), y.eval(t));
                case "math.pow" -> t -> (float) Math.pow(x.eval(t), y.eval(t));
                case "math.clamp" -> t -> Math.max(y.eval(t), Math.min(z.eval(t), x.eval(t)));
                default -> constant(0f);
            };
        }
    }
}
