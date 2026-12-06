package com.mikoalopex.createpowertrain;

import java.util.List;
import com.mikoalopex.createpowertrain.content.blocks.rope_latch.RopeSlideSettings;


import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@EventBusSubscriber(modid = CreatePowertrain.MODID)
public class Config {
	private static final Logger LOGGER = LogUtils.getLogger();

	private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

	// === Cone Nozzle ===
	private static final ModConfigSpec.IntValue CONE_MAX_DISTANCE;
	private static final ModConfigSpec.DoubleValue CONE_SPEED;
	private static final ModConfigSpec.DoubleValue CONE_GRAVITY;
	private static final ModConfigSpec.DoubleValue CONE_FRICTION;

	// === Flat Nozzle ===
	private static final ModConfigSpec.IntValue FLAT_MAX_DISTANCE;
	private static final ModConfigSpec.DoubleValue FLAT_SPEED;
	private static final ModConfigSpec.DoubleValue FLAT_GRAVITY;
	private static final ModConfigSpec.DoubleValue FLAT_FRICTION;

	// === Global ===
	private static final ModConfigSpec.IntValue BUCKET_DEFAULT_HEIGHT;
	private static final ModConfigSpec.IntValue BUCKET_MAX_HEIGHT;
	private static final ModConfigSpec.IntValue BUCKET_RADIUS;
	private static final ModConfigSpec.IntValue BUCKET_WATER_CONSUMPTION;
	private static final ModConfigSpec.IntValue BUCKET_SCAN_INTERVAL;
	private static final ModConfigSpec.IntValue BUCKET_DIRECT_TRANSFER_SPEED;
	private static final ModConfigSpec.IntValue INTAKE_SCAN_RANGE;
	private static final ModConfigSpec.IntValue INTAKE_SCAN_INTERVAL;
	private static final ModConfigSpec.IntValue WIRELESS_MAX_BIND_DISTANCE;
	private static final ModConfigSpec.IntValue WIRELESS_TRANSFER_SPEED;
	private static final ModConfigSpec.IntValue HEAT_CLEAR_RADIUS;
	private static final ModConfigSpec.IntValue FULL_SWEEP_INTERVAL;
	private static final ModConfigSpec.IntValue HOSE_MAX_LENGTH;
	private static final ModConfigSpec.IntValue SHAFT_CONNECTOR_MAX_LENGTH;
	private static final ModConfigSpec.DoubleValue HOSE_SNAP_MULTIPLIER;
	private static final ModConfigSpec.IntValue HOSE_TANK_CAPACITY;
	private static final ModConfigSpec.IntValue HOSE_CONNECTOR_COOLDOWN_SECONDS;
	private static final ModConfigSpec.IntValue HOSE_PUMP_SCAN_INTERVAL;
	private static final ModConfigSpec.IntValue HOSE_TOPOLOGY_REFRESH_INTERVAL;
	private static final ModConfigSpec.DoubleValue HOSE_INPUT_SMOOTHING;
	private static final ModConfigSpec.DoubleValue HOSE_EXTERNAL_INPUT_PRESSURE_SCALE;
	private static final ModConfigSpec.DoubleValue HOSE_FLOW_TO_PRESSURE_SCALE;
	private static final ModConfigSpec.DoubleValue HOSE_PRESSURE_RECOVERY_PER_TICK;
	private static final ModConfigSpec.DoubleValue HOSE_PRESSURE_DROP_PER_TICK;
	private static final ModConfigSpec.IntValue HOSE_LOW_BUFFER_TICKS_TO_LIMIT;
	private static final ModConfigSpec.IntValue HOSE_EXTERNAL_INPUT_MEMORY_TICKS;
	private static final ModConfigSpec.IntValue HOSE_EXTERNAL_INPUT_OUTPUT_RANGE;
	private static final ModConfigSpec.DoubleValue HIGH_PRESSURE_PUMP_MULTIPLIER;
	private static final ModConfigSpec.DoubleValue HYDRAULIC_RAM_OUTPUT_RATIO;
	private static final ModConfigSpec.IntValue PIPELINE_TURBINE_MAX_OUTPUT_SPEED;
	private static final ModConfigSpec.DoubleValue PIPELINE_TURBINE_STRESS_EFFICIENCY;
	private static final ModConfigSpec.IntValue PIPELINE_TURBINE_SOURCE_SCAN_RANGE;
	private static final ModConfigSpec.IntValue NOZZLE_SPRAY_BUILDUP_TICKS;
	private static final ModConfigSpec.BooleanValue NOZZLE_THRUST_ENABLED;
	private static final ModConfigSpec.BooleanValue ROPE_LATCH_SLIDING_ENABLED;
	private static final ModConfigSpec.BooleanValue ROPE_LATCH_DEBUG_SLIDING;
	private static final ModConfigSpec.IntValue ROPE_LATCH_SCAN_INTERVAL;
	private static final ModConfigSpec.IntValue ROPE_LATCH_SEARCH_DURATION;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_FRICTION;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_GEOMETRIC_FRICTION;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_RESPONSE_GAIN;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_MAX_SPEED;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_GRAVITY_ACCELERATION;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_GRAVITY_RETENTION;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_TAUT_RATIO;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_SWING_DAMPING;
	private static final ModConfigSpec.DoubleValue ROPE_LATCH_UPPER_SWING_DAMPING;
	private static final ModConfigSpec.DoubleValue NOZZLE_THRUST_MULTIPLIER;
	private static final ModConfigSpec.ConfigValue<List<? extends String>> NOZZLE_GLOBAL_FLUID_RULES;
	private static final ModConfigSpec.DoubleValue MIST_SPREAD_RADIUS;
	private static final ModConfigSpec.DoubleValue MIST_TRANSITION_START;
	private static final ModConfigSpec.IntValue SERVER_PROJECTILES_PER_TICK;
	private static final ModConfigSpec.IntValue SERVER_MAX_ACTIVE_SPRAY_PROJECTILES;
	private static final ModConfigSpec.IntValue SERVER_HARD_MAX_ACTIVE_SPRAY_PROJECTILES;
	private static final ModConfigSpec.IntValue SPRAY_AUXILIARY_INTERVAL;
	private static final ModConfigSpec.IntValue SPRAY_SABLE_PROCESSING_INTERVAL;
	private static final ModConfigSpec.IntValue SPRAY_RECIPE_PROCESSING_BUDGET;
	private static final ModConfigSpec.IntValue SPRAY_MAX_ACTIVE_NOZZLES_BEFORE_DEGRADE;
	private static final ModConfigSpec.IntValue NOZZLE_IGNITION_CHANCE;
	private static final ModConfigSpec.BooleanValue CDG_IGNITION_ENABLED;
	private static final ModConfigSpec.DoubleValue FLAME_PROPAGATION_RADIUS;
	private static final ModConfigSpec.DoubleValue CONTROLLER_CREATIVE_RPM;
	private static final ModConfigSpec.BooleanValue FIREFIGHTER_EXTINGUISH_RECORDS_ENABLED;

	static {
		BUILDER.push("RopeLatch");
		ROPE_LATCH_UPPER_SWING_DAMPING = BUILDER.comment("Attached tailhook pitch damping in the 70-30 degree range (0-0.99). Higher values slow the response.")
			.translation("createpowertrain.configuration.RopeLatch.UpperSwingDamping")
			.defineInRange("UpperSwingDamping", RopeSlideSettings.DEFAULT.upperSwingDamping(), 0.0, 0.99);
		ROPE_LATCH_SWING_DAMPING = BUILDER.comment("Attached tailhook pitch damping in the 30-0 degree range (0-0.99). Higher values slow the response; deployment is unaffected.")
			.translation("createpowertrain.configuration.RopeLatch.SwingDamping")
			.defineInRange("SwingDamping", RopeSlideSettings.DEFAULT.swingDamping(), 0.0, 0.99);
		ROPE_LATCH_SCAN_INTERVAL = BUILDER.comment("Scan once every N ticks while armed. Shared per-tick work budgets still apply.")
			.translation("createpowertrain.configuration.RopeLatch.ScanIntervalTicks")
			.defineInRange("ScanIntervalTicks", 10, 1, 60);
		ROPE_LATCH_SEARCH_DURATION = BUILDER.comment("Search window in seconds after a redstone trigger. Applies to the next trigger.")
			.translation("createpowertrain.configuration.RopeLatch.SearchDurationSeconds")
			.defineInRange("SearchDurationSeconds", 30, 5, 60);
		ROPE_LATCH_SLIDING_ENABLED = BUILDER
			.comment("Default mode for newly placed rope hooks: true for sliding, false for locked. Each block's empty-hand mode dial can override this.")
			.define("SlidingEnabled", true);
		ROPE_LATCH_DEBUG_SLIDING = BUILDER
			.comment("Log loaded latch state and sliding measurements every five seconds for troubleshooting. Disabled by default.")
			.define("DebugSliding", false);
		ROPE_LATCH_FRICTION = BUILDER.comment("Stretch difference dead zone. Lower values respond to smaller differences.")
			.translation("createpowertrain.configuration.RopeLatch.Friction")
			.defineInRange("Friction", RopeSlideSettings.DEFAULT.friction(), 0.0, 1.0);
		ROPE_LATCH_GEOMETRIC_FRICTION = BUILDER.comment("Geometric tautness difference dead zone. Lower values are more sensitive.")
			.translation("createpowertrain.configuration.RopeLatch.GeometricFriction")
			.defineInRange("GeometricFriction", RopeSlideSettings.DEFAULT.geometricFriction(), 0.0, 1.0);
		ROPE_LATCH_RESPONSE_GAIN = BUILDER.comment("Length-transfer response to stretch and geometric differences.")
			.translation("createpowertrain.configuration.RopeLatch.ResponseGain")
			.defineInRange("ResponseGain", RopeSlideSettings.DEFAULT.responseGain(), 0.0, 10000.0);
		ROPE_LATCH_MAX_SPEED = BUILDER.comment("Maximum length transfer in blocks per second. High values may cause solver jolts.")
			.translation("createpowertrain.configuration.RopeLatch.MaxSpeed")
			.defineInRange("MaxSpeed", RopeSlideSettings.DEFAULT.maxSpeed(), 0.0, 100.0);
		ROPE_LATCH_GRAVITY_ACCELERATION = BUILDER.comment("Approximate downhill acceleration for a moving latch in blocks per second squared.")
			.translation("createpowertrain.configuration.RopeLatch.GravityAcceleration")
			.defineInRange("GravityAcceleration", RopeSlideSettings.DEFAULT.gravityAcceleration(), 0.0, 100.0);
		ROPE_LATCH_GRAVITY_RETENTION = BUILDER.comment("Gravity velocity retained each tick. Closer to one means less damping.")
			.translation("createpowertrain.configuration.RopeLatch.GravityVelocityRetention")
			.defineInRange("GravityVelocityRetention", RopeSlideSettings.DEFAULT.gravityRetention(), 0.0, 1.0);
		ROPE_LATCH_TAUT_RATIO = BUILDER.comment("Endpoint distance divided by rest length required to treat a rope as taut.")
			.translation("createpowertrain.configuration.RopeLatch.TautRatio")
			.defineInRange("TautRatio", RopeSlideSettings.DEFAULT.tautRatio(), 0.5, 1.0);
		BUILDER.pop();
		BUILDER.push("ConeNozzle");
		CONE_MAX_DISTANCE = BUILDER
			.comment("Maximum effective spray distance of the cone firefighting nozzle in blocks (1-512). Clamped to the physical limit imposed by projectile speed and friction.")
			.defineInRange("MaxDistance(blocks)", 50, 1, 512);
		CONE_SPEED = BUILDER
			.comment("Muzzle velocity of cone nozzle spray droplets in blocks per tick (0.5-10.0). Higher = farther reach and flatter trajectory.")
			.defineInRange("ProjectileSpeed", 1.8, 0.5, 10.0);
		CONE_GRAVITY = BUILDER
			.comment("Downward acceleration per tick for cone nozzle droplets (0.0-0.1). Default 0.015 matches vanilla projectile gravity.")
			.defineInRange("ProjectileGravity", 0.015, 0.0, 0.1);
		CONE_FRICTION = BUILDER
			.comment("Air friction retention per tick for cone nozzle droplets (0.8-0.999). Velocity is multiplied by this value each tick. Higher = droplets carry farther.")
			.defineInRange("ProjectileFriction", 0.97, 0.8, 0.999);
		BUILDER.pop();

		BUILDER.push("FlatNozzle");
		FLAT_MAX_DISTANCE = BUILDER
			.comment("Maximum effective spray distance of the flat spray nozzle in blocks (1-512). Clamped to the physical limit imposed by projectile speed and friction.")
			.defineInRange("MaxDistance(blocks)", 35, 1, 512);
		FLAT_SPEED = BUILDER
			.comment("Muzzle velocity of flat nozzle spray droplets in blocks per tick (0.5-10.0).")
			.defineInRange("ProjectileSpeed", 1.5, 0.5, 10.0);
		FLAT_GRAVITY = BUILDER
			.comment("Downward acceleration per tick for flat nozzle droplets (0.0-0.1).")
			.defineInRange("ProjectileGravity", 0.0125, 0.0, 0.1);
		FLAT_FRICTION = BUILDER
			.comment("Air friction retention per tick for flat nozzle droplets (0.8-0.999).")
			.defineInRange("ProjectileFriction", 0.97, 0.8, 0.999);
		BUILDER.pop();

		BUILDER.push("BucketController");
		BUCKET_DEFAULT_HEIGHT = BUILDER
			.comment("Default spray height, initial scroll value when the block is placed (1-256). Players can adjust this on the block itself via the value board")
			.defineInRange("DefaultHeight(blocks)", 64, 1, 256);
		BUCKET_MAX_HEIGHT = BUILDER
			.comment("Maximum spray height the player can set on the value board (1-256). Caps the scroll value, not the board UI range")
			.defineInRange("MaxHeight(blocks)", 256, 1, 256);
		BUCKET_RADIUS = BUILDER
			.comment("Extinguishing cylinder radius of the bucket controller (1-128)")
			.defineInRange("Radius(blocks)", 16, 1, 128);
		BUCKET_WATER_CONSUMPTION = BUILDER
			.comment("Water consumption rate of the bucket controller (1-10000)")
			.defineInRange("WaterConsumption(mB/s)", 200, 1, 10000);
		BUCKET_SCAN_INTERVAL = BUILDER
			.comment("Ticks between each fire scan of the bucket controller (1-40). Lower = faster extinguishing but more CPU load")
			.defineInRange("ScanInterval(tick)", 5, 1, 40);
		BUCKET_DIRECT_TRANSFER_SPEED = BUILDER
			.comment("Fluid transfer rate (mB/tick) when the bucket controller pulls directly from an adjacent fluid tank or vessel (1-10000)")
			.defineInRange("DirectTransferSpeed(mB/tick)", 500, 1, 10000);
		BUILDER.pop();

		BUILDER.push("WaterIntake");
		INTAKE_SCAN_RANGE = BUILDER
			.comment("Radius the water intake scans for infinite water sources (1-64)")
			.defineInRange("ScanRange(blocks)", 16, 1, 64);
		INTAKE_SCAN_INTERVAL = BUILDER
			.comment("Ticks between each water source scan of the water intake (1-200). Higher = less CPU load")
			.defineInRange("ScanInterval(tick)", 40, 1, 200);
		BUILDER.pop();

		BUILDER.push("WirelessTransfer");
		WIRELESS_MAX_BIND_DISTANCE = BUILDER
			.comment("Maximum distance between water intake and bound bucket controller (1-256)")
			.defineInRange("MaxBindDistance(blocks)", 32, 1, 256);
		WIRELESS_TRANSFER_SPEED = BUILDER
			.comment("Wireless transfer rate between water intake and bound bucket controller (1-64)")
			.defineInRange("TransferSpeed(B/tick)", 5, 1, 64);
		BUILDER.pop();

		BUILDER.push("FireExtinguish");
		HEAT_CLEAR_RADIUS = BUILDER
			.comment("Radius (in blocks) around an extinguished fire to clear TFC Wildfire smolder heat (0-8). Larger values prevent re-ignition more aggressively")
			.defineInRange("HeatClearRadius(blocks)", 2, 0, 8);
		FULL_SWEEP_INTERVAL = BUILDER
			.comment("Ticks between full-area fire sweeps (1-6000). The sweep ignores obstacles to catch all fires in range. Lower = faster catch but more CPU load")
			.defineInRange("FullSweepInterval(ticks)", 100, 1, 6000);
		BUILDER.pop();

		BUILDER.push("FireHose");
		HOSE_MAX_LENGTH = BUILDER
			.comment("Maximum distance (blocks) between fire hose endpoints before snapping (1-32)")
			.defineInRange("hoseMaxLength", 16, 1, 32);
		HOSE_SNAP_MULTIPLIER = BUILDER
			.comment("Snap distance multiplier. Actual snap distance = maxLength * snapMultiplier (1.0-4.0)")
			.defineInRange("hoseSnapMultiplier", 1.5, 1.0, 4.0);
		HOSE_TANK_CAPACITY = BUILDER
			.comment("Shared internal fluid buffer of one fire hose pair (100-64000 mB). Larger buffers tolerate high-flow custom pumps and long hose chains better.")
			.defineInRange("hoseTankCapacity", 1000, 100, 64000);
		HOSE_CONNECTOR_COOLDOWN_SECONDS = BUILDER
			.comment("Easy Connector cooldown after connecting or disconnecting, in seconds (0-30). Set to 0 to disable the cooldown.")
			.defineInRange("connectorCooldownSeconds", 5, 0, 30);
		BUILDER.pop();

		BUILDER.push("ShaftConnector");
		SHAFT_CONNECTOR_MAX_LENGTH = BUILDER
			.comment("Maximum pairing distance in blocks (1-256). Connected shafts flash red and disconnect after 3 seconds beyond this distance plus 2 blocks.")
			.defineInRange("shaftConnectorMaxLength", 16, 1, 256);
		BUILDER.pop();

		BUILDER.push("FireHosePressure");
		HOSE_PUMP_SCAN_INTERVAL = BUILDER
			.comment("Ticks between fire hose source scans (1-100). Lower updates pump direction and adjacent hose chains faster, but costs more CPU.")
			.defineInRange("pumpScanInterval(ticks)", 5, 1, 100);
		HOSE_TOPOLOGY_REFRESH_INTERVAL = BUILDER
			.comment("Ticks between remote output topology refreshes (1-200). Lower reacts faster to pipe edits far from the hose output, but costs more CPU.")
			.defineInRange("topologyRefreshInterval(ticks)", 20, 1, 200);
		HOSE_INPUT_SMOOTHING = BUILDER
			.comment("Smoothing factor for observed hose input flow (0.01-1.0). Higher reacts faster; lower is more stable.")
			.defineInRange("inputSmoothing", 0.15, 0.01, 1.0);
		HOSE_EXTERNAL_INPUT_PRESSURE_SCALE = BUILDER
			.comment("Pressure inferred from generic external fluid insertion. pressure = mB/t * this value. Create pump baseline: 128 mB/t -> 256 pressure, so default is 2.0.")
			.defineInRange("externalInputPressureScale", 2.0, 0.1, 64.0);
		HOSE_FLOW_TO_PRESSURE_SCALE = BUILDER
			.comment("Compatibility limiter estimate for how much pressure the observed input flow can sustain. Higher is more permissive for custom pumps; lower limits output sooner when the buffer runs dry.")
			.defineInRange("observedFlowPressureScale", 4.0, 0.1, 64.0);
		HOSE_PRESSURE_RECOVERY_PER_TICK = BUILDER
			.comment("Maximum pressure recovered per tick after the hose has enough input again (1-4096).")
			.defineInRange("pressureRecoveryPerTick", 32.0, 1.0, 4096.0);
		HOSE_PRESSURE_DROP_PER_TICK = BUILDER
			.comment("Maximum pressure dropped per tick when the hose detects sustained under-supply (1-4096).")
			.defineInRange("pressureDropPerTick", 48.0, 1.0, 4096.0);
		HOSE_LOW_BUFFER_TICKS_TO_LIMIT = BUILDER
			.comment("Consecutive low-buffer ticks before dynamic output limiting starts (1-200). Higher tolerates brief bursts; lower protects small buffers sooner.")
			.defineInRange("lowBufferTicksToLimit", 10, 1, 200);
		HOSE_EXTERNAL_INPUT_MEMORY_TICKS = BUILDER
			.comment("Ticks to remember generic external fluid insertion as a hose source after the last fill call (1-100).")
			.defineInRange("externalInputMemoryTicks", 10, 1, 100);
		HOSE_EXTERNAL_INPUT_OUTPUT_RANGE = BUILDER
			.comment("Output pipe propagation range when a generic non-Create fluid source inserts into a hose and the opposite end drives a Create pipe network (4-64).")
			.defineInRange("externalInputOutputRange(blocks)", 16, 4, 64);
		BUILDER.pop();

		BUILDER.push("HighPressurePump");
		HIGH_PRESSURE_PUMP_MULTIPLIER = BUILDER
			.comment("Amplification multiplier relative to Create's mechanical pump. This scales both pressure and pipe propagation range. Default 2.0 means 2x pressure and 2x Create pump range.")
			.defineInRange("amplificationMultiplier", 2.0, 1.0, 16.0);
		BUILDER.pop();

		BUILDER.push("HydraulicRam");
		HYDRAULIC_RAM_OUTPUT_RATIO = BUILDER
			.comment("Fraction of the hydraulic ram's charged buffer that is pumped out. The remaining fluid is consumed by the water hammer cycle.")
			.defineInRange("outputRatio", 0.5, 0.0, 1.0);
		BUILDER.pop();

		BUILDER.push("PipelineTurbine");
		PIPELINE_TURBINE_MAX_OUTPUT_SPEED = BUILDER
			.comment("Maximum rotation speed produced by the pipeline turbine after pressure conversion. Default 256; raise this if custom pumps provide higher pressure.")
			.defineInRange("maxOutputSpeed", 256, 64, Integer.MAX_VALUE);
		PIPELINE_TURBINE_STRESS_EFFICIENCY = BUILDER
			.comment("Fraction of the detected pressure source stress cost recovered by the pipeline turbine (0.0-1.0). Default 0.75 prevents stress-positive loops.")
			.defineInRange("stressEfficiency", 0.75, 0.0, 1.0);
		PIPELINE_TURBINE_SOURCE_SCAN_RANGE = BUILDER
			.comment("Maximum pipe distance the pipeline turbine scans to identify the pressure source for stress recovery (4-256).")
			.defineInRange("sourceScanRange(blocks)", 64, 4, 256);
		BUILDER.pop();

		BUILDER.push("NozzleFireChance");
		NOZZLE_IGNITION_CHANCE = BUILDER
			.comment("Probability (0-100%) per air block per tick that lava/ignited spray places fire (wide cone only; projectile core path is 100%)")
			.translation("createpowertrain.config.nozzleFireChance")
			.defineInRange("NozzleFireChance", 100, 0, 100);
		BUILDER.pop();

		BUILDER.push("NozzleSpray");
		SERVER_PROJECTILES_PER_TICK = BUILDER
			.comment("Number of projectile entities spawned per tick on the server for game logic (1-10). Lower TPS cost. Visual density comes from client particles")
			.defineInRange("serverProjectilesPerTick", 1, 1, 10);
		SERVER_MAX_ACTIVE_SPRAY_PROJECTILES = BUILDER
			.comment("Soft target for active spray projectiles simulated by all spray devices on the server (64-4096). Above this value, nozzles keep working but create new projectiles more slowly.")
			.defineInRange("serverMaxActiveSprayProjectiles", 768, 64, 4096);
		SERVER_HARD_MAX_ACTIVE_SPRAY_PROJECTILES = BUILDER
			.comment("Absolute cap for active spray projectiles simulated by all spray devices on the server (64-8192). This prevents runaway load if many nozzles are stacked.")
			.defineInRange("serverHardMaxActiveSprayProjectiles", 1536, 64, 8192);
		SPRAY_AUXILIARY_INTERVAL = BUILDER
			.comment("Ticks between auxiliary spray processing passes such as depot recipes and item processing (1-100). Fire extinguishing is not delayed by this value.")
			.defineInRange("sprayAuxiliaryInterval", 5, 1, 100);
		SPRAY_SABLE_PROCESSING_INTERVAL = BUILDER
			.comment("Ticks between auxiliary processing passes projected into Sable sub-structures (1-200). Higher values reduce TPS load when many moving sub-structures are sprayed.")
			.defineInRange("spraySableProcessingInterval", 10, 1, 200);
		SPRAY_RECIPE_PROCESSING_BUDGET = BUILDER
			.comment("Maximum depot/block-entity recipe candidates processed by one spray source per auxiliary pass (0-512). 0 disables depot recipe processing from spray.")
			.defineInRange("sprayRecipeProcessingBudget", 16, 0, 512);
		SPRAY_MAX_ACTIVE_NOZZLES_BEFORE_DEGRADE = BUILDER
			.comment("Approximate active spray sources before auxiliary processing is automatically slowed down (1-256). Use this to tune large server builds.")
			.defineInRange("sprayMaxActiveNozzlesBeforeDegrade", 20, 1, 256);
		MIST_TRANSITION_START = BUILDER
			.comment("Fraction of projectile lifetime (0.0-1.0) where the stream begins breaking into mist. 0.6 = mist starts at 60% of max range")
			.defineInRange("mistTransitionStart", 0.6, 0.0, 1.0);
		MIST_SPREAD_RADIUS = BUILDER
			.comment("Maximum random spread radius (blocks) of mist particles around the projectile (0.5-8.0)")
			.defineInRange("mistSpreadRadius", 2.0, 0.5, 8.0);
		NOZZLE_SPRAY_BUILDUP_TICKS = BUILDER
			.comment("Ticks for the spray range to build up from 0 to full distance when the nozzle starts spraying (1-60). Uses ease-in quadratic curve for natural pressure buildup feel")
			.translation("createpowertrain.config.nozzleBuildupTicks")
			.defineInRange("BuildupTicks", 20, 1, 60);
		NOZZLE_THRUST_ENABLED = BUILDER
			.comment("Whether spray nozzles produce recoil thrust on the contraption. True = nozzles push the contraption backward when spraying")
			.define("nozzleThrustEnabled", true);
		NOZZLE_THRUST_MULTIPLIER = BUILDER
			.comment("Global recoil thrust multiplier for nozzle spray (0.0-500.0). At 10.0, a flat nozzle at full range with water produces ~10N of thrust")
			.defineInRange("nozzleThrustMultiplier", 10.0, 0.0, 500.0);
		NOZZLE_GLOBAL_FLUID_RULES = BUILDER
			.comment(
				"Global locked nozzle fluid rules. Players can view these rules but cannot edit them with the configurator.",
				"Format: one JSON object per list entry.",
				"Example: {\"fluid\":\"modid:fluid\",\"colors\":[{\"rgb\":\"#4D8CFF\",\"weight\":60},{\"rgb\":\"#8FCBFF\",\"weight\":25},{\"rgb\":\"#245EBF\",\"weight\":15}],\"flammable\":false,\"extinguishing\":true,\"igniting\":false,\"effects\":[\"minecraft:speed\"],\"fan_processing\":\"create:splashing\"}",
				"Supported fields: fluid, colors[3].rgb, colors[3].weight, flammable, extinguishing, igniting, effects, fan_processing.")
			.defineListAllowEmpty("globalFluidRules", List.of(), () -> "", value -> value instanceof String);
		BUILDER.pop();

		BUILDER.push("CDGCompat");
		CDG_IGNITION_ENABLED = BUILDER
			.comment("When Create Diesel Generators is installed, allow flammable fuel spray to be ignited by fire sources (fire blocks, lava, campfires, CDG lighters, CDG chemical projectiles). Ignited spray places fire blocks (same as LAVA) and particle effect changes to match CDG's ignited spray")
			.define("cdgIgnitionEnabled", true);
		FLAME_PROPAGATION_RADIUS = BUILDER
			.comment("Maximum distance (blocks) between projectiles for flame propagation along the spray stream. Ignited projectiles ignite nearby unignited flammable projectiles within this radius")
			.defineInRange("flamePropagationRadius", 3.0, 0.5, 16.0);
		BUILDER.pop();

		BUILDER.push("FirefighterHandbook");
		FIREFIGHTER_EXTINGUISH_RECORDS_ENABLED = BUILDER
			.comment("Whether the server keeps authoritative firefighter extinguish records for the Firefighter Handbook.")
			.define("extinguishRecordsEnabled", true);
		BUILDER.pop();

		BUILDER.push("ContraptionController");
		CONTROLLER_CREATIVE_RPM = BUILDER
			.comment("Target speed in RPM used by a creative-mode contraption controller when no kinetic input is present (0-1024).")
			.defineInRange("creativeRpm", 32.0, 0.0, 1024.0);
		BUILDER.pop();
	}

	static final ModConfigSpec SPEC = BUILDER.build();

	// Cone nozzle
	public static int coneNozzleMaxDistance;
	public static double coneNozzleSpeed;
	public static double coneNozzleGravity;
	public static double coneNozzleFriction;

	// Flat nozzle
	public static int flatNozzleMaxDistance;
	public static double flatNozzleSpeed;
	public static double flatNozzleGravity;
	public static double flatNozzleFriction;

	// Global
	public static int bucketDefaultHeight;
	public static int bucketMaxHeight;
	public static int bucketRadius;
	public static int bucketWaterConsumption;
	public static int bucketScanInterval;
	public static int bucketDirectTransferSpeed;
	public static int intakeScanRange;
	public static int intakeScanInterval;
	public static int wirelessMaxBindDistance;
	public static int wirelessTransferSpeed;
	public static int heatClearRadius;
	public static int fullSweepInterval;
	public static int hoseMaxLength;
	public static int shaftConnectorMaxLength;
	public static double hoseSnapMultiplier;
	public static int hoseTankCapacity;
	public static int hoseConnectorCooldownSeconds = 5;
	public static int hosePumpScanInterval;
	public static int hoseTopologyRefreshInterval;
	public static float hoseInputSmoothing;
	public static float hoseExternalInputPressureScale;
	public static float hoseFlowToPressureScale;
	public static float hosePressureRecoveryPerTick;
	public static float hosePressureDropPerTick;
	public static int hoseLowBufferTicksToLimit;
	public static int hoseExternalInputMemoryTicks;
	public static int hoseExternalInputOutputRange;
	public static float highPressurePumpMultiplier;
	public static double hydraulicRamOutputRatio = 0.5;
	public static int pipelineTurbineMaxOutputSpeed;
	public static float pipelineTurbineStressEfficiency;
	public static int pipelineTurbineSourceScanRange;
	public static int nozzleSprayBuildupTicks;
	public static double mistSpreadRadius;
	public static double mistTransitionStart;
	public static int serverProjectilesPerTick;
	public static int serverMaxActiveSprayProjectiles;
	public static int serverHardMaxActiveSprayProjectiles;
	public static int sprayAuxiliaryInterval;
	public static int spraySableProcessingInterval;
	public static int sprayRecipeProcessingBudget;
	public static int sprayMaxActiveNozzlesBeforeDegrade;
	public static int nozzleIgnitionChance;
	public static boolean nozzleThrustEnabled;
	public static boolean ropeLatchSlidingEnabled = true;
	public static boolean ropeLatchDebugSliding;
	public static volatile RopeSlideSettings ropeLatchSlideSettings = RopeSlideSettings.DEFAULT;
	public static volatile double controllerCreativeRpm = 32.0;

	public static boolean saveRopeSlideSettings(RopeSlideSettings settings) {
		if (settings.scanIntervalTicks() < 1 || settings.scanIntervalTicks() > 60
				|| settings.searchDurationSeconds() < 5 || settings.searchDurationSeconds() > 60) return false;
		double[] values = {settings.friction(), settings.geometricFriction(), settings.responseGain(),
			settings.maxSpeed(), settings.gravityAcceleration(), settings.gravityRetention(), settings.tautRatio(), settings.swingDamping(), settings.upperSwingDamping()};
		ModConfigSpec.DoubleValue[] entries = {ROPE_LATCH_FRICTION, ROPE_LATCH_GEOMETRIC_FRICTION,
			ROPE_LATCH_RESPONSE_GAIN, ROPE_LATCH_MAX_SPEED, ROPE_LATCH_GRAVITY_ACCELERATION,
			ROPE_LATCH_GRAVITY_RETENTION, ROPE_LATCH_TAUT_RATIO, ROPE_LATCH_SWING_DAMPING, ROPE_LATCH_UPPER_SWING_DAMPING};
		for (int i = 0; i < values.length; i++)
			if (!Double.isFinite(values[i]) || !SPEC.getSpec().<ModConfigSpec.ValueSpec>get(entries[i].getPath()).test(values[i]))
				return false;
		for (int i = 0; i < values.length; i++) entries[i].set(values[i]);
		ROPE_LATCH_SCAN_INTERVAL.set(settings.scanIntervalTicks());
		ROPE_LATCH_SEARCH_DURATION.set(settings.searchDurationSeconds());
		SPEC.save();
		ropeLatchSlideSettings = settings;
		return true;
	}
	public static double nozzleThrustMultiplier;
	public static List<? extends String> nozzleGlobalFluidRules = List.of();
	public static boolean cdgIgnitionEnabled;
	public static double flamePropagationRadius;
	public static boolean firefighterExtinguishRecordsEnabled;

	@SubscribeEvent
	static void onLoad(final ModConfigEvent event) {
		if (event instanceof ModConfigEvent.Unloading)
			return;
		if (event.getConfig().getSpec() != SPEC)
			return;

		coneNozzleMaxDistance = CONE_MAX_DISTANCE.get();
		coneNozzleSpeed = CONE_SPEED.get();
		coneNozzleGravity = CONE_GRAVITY.get();
		coneNozzleFriction = CONE_FRICTION.get();

		flatNozzleMaxDistance = FLAT_MAX_DISTANCE.get();
		flatNozzleSpeed = FLAT_SPEED.get();
		flatNozzleGravity = FLAT_GRAVITY.get();
		flatNozzleFriction = FLAT_FRICTION.get();

		bucketDefaultHeight = BUCKET_DEFAULT_HEIGHT.get();
		bucketMaxHeight = BUCKET_MAX_HEIGHT.get();
		bucketRadius = BUCKET_RADIUS.get();
		bucketWaterConsumption = BUCKET_WATER_CONSUMPTION.get();
		bucketScanInterval = BUCKET_SCAN_INTERVAL.get();
		bucketDirectTransferSpeed = BUCKET_DIRECT_TRANSFER_SPEED.get();
		intakeScanRange = INTAKE_SCAN_RANGE.get();
		intakeScanInterval = INTAKE_SCAN_INTERVAL.get();
		wirelessMaxBindDistance = WIRELESS_MAX_BIND_DISTANCE.get();
		wirelessTransferSpeed = WIRELESS_TRANSFER_SPEED.get() * 1000;
		heatClearRadius = HEAT_CLEAR_RADIUS.get();
		fullSweepInterval = FULL_SWEEP_INTERVAL.get();
		hoseMaxLength = HOSE_MAX_LENGTH.get();
		shaftConnectorMaxLength = SHAFT_CONNECTOR_MAX_LENGTH.get();
		hoseSnapMultiplier = HOSE_SNAP_MULTIPLIER.get();
		hoseTankCapacity = HOSE_TANK_CAPACITY.get();
		hoseConnectorCooldownSeconds = HOSE_CONNECTOR_COOLDOWN_SECONDS.get();
		hosePumpScanInterval = HOSE_PUMP_SCAN_INTERVAL.get();
		hoseTopologyRefreshInterval = HOSE_TOPOLOGY_REFRESH_INTERVAL.get();
		hoseInputSmoothing = HOSE_INPUT_SMOOTHING.get().floatValue();
		hoseExternalInputPressureScale = HOSE_EXTERNAL_INPUT_PRESSURE_SCALE.get().floatValue();
		hoseFlowToPressureScale = HOSE_FLOW_TO_PRESSURE_SCALE.get().floatValue();
		hosePressureRecoveryPerTick = HOSE_PRESSURE_RECOVERY_PER_TICK.get().floatValue();
		hosePressureDropPerTick = HOSE_PRESSURE_DROP_PER_TICK.get().floatValue();
		hoseLowBufferTicksToLimit = HOSE_LOW_BUFFER_TICKS_TO_LIMIT.get();
		hoseExternalInputMemoryTicks = HOSE_EXTERNAL_INPUT_MEMORY_TICKS.get();
		hoseExternalInputOutputRange = HOSE_EXTERNAL_INPUT_OUTPUT_RANGE.get();
		highPressurePumpMultiplier = HIGH_PRESSURE_PUMP_MULTIPLIER.get().floatValue();
		hydraulicRamOutputRatio = HYDRAULIC_RAM_OUTPUT_RATIO.get();
		pipelineTurbineMaxOutputSpeed = PIPELINE_TURBINE_MAX_OUTPUT_SPEED.get();
		pipelineTurbineStressEfficiency = PIPELINE_TURBINE_STRESS_EFFICIENCY.get().floatValue();
		pipelineTurbineSourceScanRange = PIPELINE_TURBINE_SOURCE_SCAN_RANGE.get();
		nozzleSprayBuildupTicks = NOZZLE_SPRAY_BUILDUP_TICKS.get();
		mistSpreadRadius = MIST_SPREAD_RADIUS.get();
		mistTransitionStart = MIST_TRANSITION_START.get();
		serverProjectilesPerTick = SERVER_PROJECTILES_PER_TICK.get();
		serverMaxActiveSprayProjectiles = SERVER_MAX_ACTIVE_SPRAY_PROJECTILES.get();
		serverHardMaxActiveSprayProjectiles = Math.max(serverMaxActiveSprayProjectiles,
			SERVER_HARD_MAX_ACTIVE_SPRAY_PROJECTILES.get());
		sprayAuxiliaryInterval = SPRAY_AUXILIARY_INTERVAL.get();
		spraySableProcessingInterval = SPRAY_SABLE_PROCESSING_INTERVAL.get();
		sprayRecipeProcessingBudget = SPRAY_RECIPE_PROCESSING_BUDGET.get();
		sprayMaxActiveNozzlesBeforeDegrade = SPRAY_MAX_ACTIVE_NOZZLES_BEFORE_DEGRADE.get();
		nozzleIgnitionChance = NOZZLE_IGNITION_CHANCE.get();
		nozzleThrustEnabled = NOZZLE_THRUST_ENABLED.get();
		controllerCreativeRpm = CONTROLLER_CREATIVE_RPM.get();
		ropeLatchSlidingEnabled = ROPE_LATCH_SLIDING_ENABLED.get();
		ropeLatchDebugSliding = ROPE_LATCH_DEBUG_SLIDING.get();
		ropeLatchSlideSettings = new RopeSlideSettings(
			ROPE_LATCH_FRICTION.get(),
			ROPE_LATCH_GEOMETRIC_FRICTION.get(),
			ROPE_LATCH_RESPONSE_GAIN.get(),
			ROPE_LATCH_MAX_SPEED.get(),
			ROPE_LATCH_GRAVITY_ACCELERATION.get(),
			ROPE_LATCH_GRAVITY_RETENTION.get(),
			ROPE_LATCH_TAUT_RATIO.get(), ROPE_LATCH_SCAN_INTERVAL.get(), ROPE_LATCH_SEARCH_DURATION.get(), ROPE_LATCH_SWING_DAMPING.get(), ROPE_LATCH_UPPER_SWING_DAMPING.get());
		nozzleThrustMultiplier = NOZZLE_THRUST_MULTIPLIER.get();
		nozzleGlobalFluidRules = List.copyOf(NOZZLE_GLOBAL_FLUID_RULES.get());
		cdgIgnitionEnabled = CDG_IGNITION_ENABLED.get();
		flamePropagationRadius = FLAME_PROPAGATION_RADIUS.get();
		firefighterExtinguishRecordsEnabled = FIREFIGHTER_EXTINGUISH_RECORDS_ENABLED.get();

		// Physics clamping: cap MaxDistance at floor(speed / (1 - friction))
		coneNozzleMaxDistance = clampToPhysics(coneNozzleMaxDistance, coneNozzleSpeed, coneNozzleFriction, "ConeNozzle");
		flatNozzleMaxDistance = clampToPhysics(flatNozzleMaxDistance, flatNozzleSpeed, flatNozzleFriction, "FlatNozzle");
	}

	private static int clampToPhysics(int configured, double speed, double friction, String nozzleName) {
		int physicsMax = (int) Math.floor(speed / (1.0 - friction));
		if (configured > physicsMax) {
			LOGGER.warn("{} MaxDistance {} exceeds physical limit {} (speed={}, friction={}). Clamping to {}.",
				nozzleName, configured, physicsMax, speed, friction, physicsMax);
			return physicsMax;
		}
		return configured;
	}
}
