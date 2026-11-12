package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.screenshottests.api.ScreenshotScenario;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class Scenarios {

    public static final List<ScreenshotScenario> ALL = List.of(
        new MachinesScenario(),
        new ConduitsScenario(),
        new DecorationScenario(),
        new PowerScenario(),
        new ItemsScenario(),
        new MachineGuisScenario(),
        new WorldRenderScenario(),
        new SpecialItemsScenario(),
        new WorldInGuiScenario(),
        new GliderScenario(),
        // Written without a client run (2026-11-12); no references yet, see docs/testing.md.
        new ConduitGuisScenario(),
        new AllMachineGuisScenario(),
        new FilterGuisScenario(),
        new WrenchIoConfigScenario(),
        new ConduitProbeScenario(),
        new ItemBarsScenario(),
        new JeiScenario());

    private Scenarios() {
    }

    /** Scenarios whose name is in the comma separated filter; all if it is blank. */
    public static List<ScreenshotScenario> select(String filter) {
        if (filter == null || filter.isBlank()) {
            return ALL;
        }

        Set<String> names = Arrays.stream(filter.split(",")).map(s -> s.strip().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        var selected = ALL.stream().filter(s -> names.contains(s.name())).toList();
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("No screenshot scenario matches '" + filter + "', known: "
                + ALL.stream().map(ScreenshotScenario::name).toList());
        }

        return selected;
    }
}
