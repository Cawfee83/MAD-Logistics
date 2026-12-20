package com.cawfee83.logistics;

import java.util.*;
import static com.cawfee83.logistics.MailClaims.Option;

public class MailClaimsCheck {
    public static void main(String[] args){
        var near=new Option(11,4,"Gary");
        var far=new Option(12,25,"Phil");
        var both=List.of(far,near);
        var first=MailClaims.resolve(Map.of(),Map.of(1L,both));
        assert first.equals(Map.of(1L,11L));
        var second=MailClaims.resolve(first,Map.of(1L,both,2L,both,3L,List.of(near)));
        assert second.equals(Map.of(1L,11L,2L,12L));
        assert MailClaims.resolve(second,Map.of(2L,both)).equals(second);
        assert MailClaims.resolve(second,Map.of(1L,both,2L,both)).equals(second);
        assert MailClaims.resolve(first,Map.of(1L,List.of(),2L,both)).equals(Map.of(2L,11L));
        assert MailClaims.resolve(Map.of(2L,12L),Map.of(2L,both)).equals(Map.of(2L,11L));
        assert MailClaims.resolve(first,Map.of(1L,List.of(far))).equals(Map.of(1L,12L));
        assert MailClaims.resolve(first,Map.of(1L,List.of())).isEmpty();
        var tied=List.of(new Option(12,4,"Phil"),near);
        assert MailClaims.resolve(Map.of(),Map.of(1L,tied)).equals(first);
        System.out.println("Mailbox ownership checks passed");
    }
}
