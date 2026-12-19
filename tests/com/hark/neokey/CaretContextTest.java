package com.hark.neokey;

public final class CaretContextTest {
    private static int pass;
    private static void ok(boolean b){if(!b)throw new AssertionError();pass++;}
    public static void main(String[] args){
        CaretContext c=CaretContext.capture("قبل "," بعد");
        ok(c.matches("قبل "," بعد"));
        ok(!c.matches("قبل", " بعد"));
        ok(!c.matches("قبل ", "بعد"));
        ok(!c.matches("قبل ", null));
        ok(CaretContext.capture(null, "") == null);
        ok(CaretContext.capture("",null) == null);
        ok(CaretContext.capture("\n😀", "ر").matches("\n😀", "ر"));
        ok(CaretContext.capture("", "").matches("", ""));
        ok(CaretContext.capture("1234567890123", "") == null);
        StringBuilder before=new StringBuilder("x"), after=new StringBuilder("y");
        c=CaretContext.capture(before,after);before.append('z');after.setCharAt(0,'q');
        ok(c.matches("x","y")&&!c.matches(before,after));
        System.out.println("CaretContextTest: "+pass+" passed, 0 failed");
    }
}
