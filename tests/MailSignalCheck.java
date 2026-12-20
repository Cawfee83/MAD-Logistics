package com.cawfee83.logistics;

public class MailSignalCheck {
    public static void main(String[] args) {
        for (int out : new int[]{64, 1, 0}) {
            for (int orders : new int[]{0, 1, 4}) {
                for (int in : new int[]{0, 32}) {
                    if (MailSignal.lit(out > 0, orders > 0) != (out + orders > 0)
                            || MailSignal.letter(in > 0) != (in > 0))
                        throw new AssertionError("Mailbox signal mismatch");
                }
            }
        }
        System.out.println("Mailbox signal checks passed");
    }
}
