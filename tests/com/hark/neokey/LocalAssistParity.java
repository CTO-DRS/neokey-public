package com.hark.neokey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.security.MessageDigest;
import java.util.HexFormat;
/** Byte-level fixture captured from the unmodified W174 Java suggestion engine at integration head 94d27e2. */
public final class LocalAssistParity {
  private static final String JAVA_SHA256 = "0b7cf304c9d49eae6177b23df05081398bfd3dd190d911ccf4ab0833a7e68d54";
  public static void main(String[] args) throws Exception {
    Locale.setDefault(Locale.forLanguageTag("tr-TR"));
    Path dir = Files.createTempDirectory("neo-assist-parity");
    try {
      Files.write(dir.resolve("en.txt"), Arrays.asList("hello", "helicopter", "helium", "hellp", "book", "bok", "apple", "ink"));
      Files.write(dir.resolve("ar.txt"), Arrays.asList("إكمال", "اكملوا", "اكتمل", "سلام", "سلامة", "سليم"));
      FakeContext c = new FakeContext(dir.toFile(), dir.toFile(), dir.toFile());
      Dictionary en = new Dictionary(c, "en"), ar = new Dictionary(c, "ar");
      DictionaryTest.await(en); DictionaryTest.await(ar);
      String[] forms={null,"","hel","Hel","HEL","heL","heellllo","hel١","boook","appleee","INK","Ink","𝄞hel","إكم","اكمل","سلاام","سَلام","سلام", "aaaaaaaaaaaaaaaaaaaaaaaaa"};
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      int n=0;
      for (String typed : forms) for (boolean arabic : new boolean[]{false,true})
        for (EditorPrivacy privacy : EditorPrivacy.values()) for (Dictionary d : new Dictionary[]{en,ar,null})
          for (int flags=0;flags<16;flags++) {
            LocalSuggestionAssist.Result r = LocalSuggestionAssist.suggest(typed,arabic,(flags&1)!=0,(flags&2)!=0,privacy,(flags&4)!=0,(flags&8)!=0,d);
            String line = (++n)+"\t"+r.completions+"\t"+r.repeatedLetterCorrection+"\n";
            digest.update(line.getBytes(StandardCharsets.UTF_8));
          }
      String actual = HexFormat.of().formatHex(digest.digest());
      if (n != 7296 || !JAVA_SHA256.equals(actual)) throw new AssertionError("local assist drift: " + n + " cases, SHA-256 " + actual);
      System.out.println("LocalAssistParity: " + n + " passed, 0 failed");
    } finally {
      Files.delete(dir.resolve("en.txt")); Files.delete(dir.resolve("ar.txt")); Files.delete(dir);
    }
  }
}
