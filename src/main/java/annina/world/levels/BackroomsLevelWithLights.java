package annina.world.levels;

import annina.world.levels.custom.Level0BackroomsLevel;

public interface BackroomsLevelWithLights {
    Level0BackroomsLevel.LightState getLightState();

    void setLightState(Level0BackroomsLevel.LightState lightState);

    enum LightState {
        ON,
        OFF,
        FLICKER,
        BLACKOUT;

        public static LightState read(String name) {
            for (LightState state : values()) {
                if (state.name().equals(name)) return state;
            }
            return ON;
        }
    }
}
