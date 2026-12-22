package app.carrules;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;

public class HomeWifiTest {
    @Test
    public void keepsSeveralNetworksAndReplacesAPasswordByName() {
        String list = HomeWifi.with("[]", "Home", "first-password");
        list = HomeWifi.with(list, "Work \"5G\"", "second-password");
        list = HomeWifi.with(list, "Home", "changed-password");

        List<String[]> networks = HomeWifi.parse(list);
        assertEquals(2, networks.size());
        assertArrayEquals(new String[] {"Home", "changed-password"}, networks.get(0));
        assertArrayEquals(new String[] {"Work \"5G\"", "second-password"}, networks.get(1));

        networks = HomeWifi.parse(HomeWifi.without(list, "Home"));
        assertEquals(1, networks.size());
        assertEquals("Work \"5G\"", networks.get(0)[0]);
    }
}
