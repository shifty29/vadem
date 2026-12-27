package dienst;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Die Anmeldung für das Postfach: ein Code, danach ein Cookie, das nur mit diesem Code entstehen konnte. */
final class Zugang {
  static final String COOKIE = "vadem-postfach";
  static final Duration VALID = Duration.ofDays(180);
  private static final int TRIES = 8;

  private final byte[] code;
  private final Map<Long, Integer> failed = new HashMap<>();
  private int failedAll;
  private Instant window = Instant.MIN;

  Zugang(String code) {
    if (code == null || code.length() < 12) throw new IllegalArgumentException("ZUGANG fehlt oder ist kürzer als 12 Zeichen");
    this.code = code.getBytes(StandardCharsets.UTF_8);
  }

  /** Nach einigen falschen Versuchen ist eine Viertelstunde Pause, für den Absender und irgendwann für alle. */
  synchronized boolean isBlocked(long who) {
    if (window.plus(Duration.ofMinutes(15)).isBefore(Instant.now())) {
      window = Instant.now();
      failed.clear();
      failedAll = 0;
    }
    return failed.getOrDefault(who, 0) >= TRIES || failedAll >= TRIES * 10;
  }

  /** Ein neuer Wert für das Cookie, oder null, wenn der Code nicht stimmt. */
  synchronized String signIn(long who, String given) {
    if (isBlocked(who)) return null;
    if (MessageDigest.isEqual(code, given.strip().getBytes(StandardCharsets.UTF_8))) return session(Instant.now().plus(VALID).getEpochSecond());
    failed.merge(who, 1, Integer::sum);
    failedAll++;
    return null;
  }

  boolean isValid(String cookie) {
    int dot = cookie.indexOf('.');
    if (dot < 1 || dot > 12 || !cookie.substring(0, dot).matches("\\d+")) return false;
    long until = Long.parseLong(cookie.substring(0, dot));
    return until > Instant.now().getEpochSecond() && MessageDigest.isEqual(session(until).getBytes(StandardCharsets.UTF_8), cookie.getBytes(StandardCharsets.UTF_8));
  }

  private String session(long until) {
    try {
      var mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(code, "HmacSHA256"));
      return until + "." + HexFormat.of().formatHex(mac.doFinal(("postfach " + until).getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
