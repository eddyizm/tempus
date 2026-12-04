package com.eddyizm.tempus.glide;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CoverCacheKeyTest {
    @Test
    public void loginParamsAreLeftOutOfTheKey() {
        String a = IPv6StringLoader.cacheKeyFor("https://m.x/rest/getCoverArt?u=me&s=abc&t=111&v=1.16&c=tempus&size=300&id=al-1");
        String b = IPv6StringLoader.cacheKeyFor("https://m.x/rest/getCoverArt?u=me&s=zzz&t=999&v=1.16&c=tempus&size=300&id=al-1");
        assertEquals("https://m.x/rest/getCoverArt?u=me&size=300&id=al-1", a);
        assertEquals(a, b);
    }

    @Test
    public void legacyPasswordAuthIsLeftOutToo() {
        assertEquals("https://m.x/rest/getCoverArt?u=me&id=al-1",
                IPv6StringLoader.cacheKeyFor("https://m.x/rest/getCoverArt?u=me&p=enc:6869&v=1.16&c=tempus&id=al-1"));
    }

    @Test
    public void otherUrlsAreUnchanged() {
        String url = "https://img.x/cover.jpg?s=1&t=2";
        assertEquals(url, IPv6StringLoader.cacheKeyFor(url));
    }
}
