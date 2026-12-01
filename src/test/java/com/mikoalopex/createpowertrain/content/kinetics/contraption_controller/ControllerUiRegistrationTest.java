package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType.BlockUI;
import com.verr1.synaxis.foundation.blockentity.NetworkBlockEntityAccess;
import com.verr1.synaxis.foundation.command.CommandRegistry;
import com.verr1.synaxis.foundation.state.StateSchema;
import com.verr1.synaxis.foundation.ui.UiElementDef;
import com.verr1.synaxis.foundation.ui.UiSchema;
import com.verr1.synaxis.foundation.ui.ldlib.LdLibNetworkUiRenderer;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import sun.misc.Unsafe;

/**
 * Exercises the real Synaxis/LdLib UI and state registration types rather than
 * duplicating the old hand-written GUI contract.
 */
public final class ControllerUiRegistrationTest {
	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();

		check(BlockUI.class.isAssignableFrom(ContraptionControllerBlock.class),
			"controller block must be an LdLib BlockUI");
		check(NetworkBlockEntityAccess.class.isAssignableFrom(ContraptionControllerBlockEntity.class),
			"controller BE must expose Synaxis NetworkBlockEntityAccess");
		check(LdLibNetworkUiRenderer.class.getMethod("render", NetworkBlockEntityAccess.class,
			net.minecraft.world.entity.player.Player.class) != null,
			"Synaxis LdLib renderer signature");

		ContraptionControllerBlockEntity controller = allocateController();
		UiSchema.Builder ui = UiSchema.builder();
		controller.defineUi(ui);
		UiSchema schema = ui.build();
		Set<String> pages = schema.pages().stream().map(page -> page.name()).collect(Collectors.toSet());
		check(pages.containsAll(Set.of("yaw", "pitch", "status", "anchors")), "UI pages: " + pages);
		Set<String> elements = schema.elements().stream().map(element -> element.id()).collect(Collectors.toSet());
		check(schema.behaviors().isEmpty(), "axis visibility behaviors: " + schema.behaviors().size());
		check(elements.containsAll(Set.of("yaw_target", "pitch_target", "yaw_angle_mode",
			"pitch_angle_mode", "yaw_angle", "pitch_angle",
			"yaw_speed", "pitch_speed", "assembled", "connected", "powered", "creative",
			"input_rpm", "stress_impact", "assemble", "disassemble")),
			"UI fields: " + elements);

		check(!elements.contains("yaw_locked") && !elements.contains("pitch_locked")
			&& !elements.contains("yaw_motion_mode") && !elements.contains("pitch_motion_mode"), "No lock or motion selector");
		var anchorPage = schema.pages().stream().filter(page -> page.name().equals("anchors")).findFirst().orElseThrow();
		check(anchorPage.groups().stream().map(group -> group.name()).toList()
			.equals(List.of("self_offset", "companion_offset")), "Synaxis anchor groups: " + anchorPage.groups());
		Map<String, String> anchorLabels = schema.elements().stream()
			.filter(element -> element.page().equals("anchors"))
			.collect(Collectors.toMap(element -> element.id(), element -> translationKey(element.label())));
		for (int axis = 0; axis < 3; axis++) {
			String suffix = new String[]{"x", "y", "z"}[axis];
			check(("gui.synaxis.dynamic_motor.field.self_" + suffix).equals(anchorLabels.get("self_offset_" + suffix)),
				"Native self label " + suffix + ": " + anchorLabels);
			check(("gui.synaxis.dynamic_motor.field.companion_" + suffix).equals(anchorLabels.get("yaw_offset_" + suffix)),
				"Native companion label " + suffix + ": " + anchorLabels);
		}
		var selfOffsetUi = element(schema, "self_offset_x");
		var companionOffsetUi = element(schema, "yaw_offset_z");
		check("gui.synaxis.dynamic_motor.field.self_offset_x.label_tooltip".equals(translationKey(selfOffsetUi.labelTooltip().orElseThrow())),
			"Native self label tooltip");
		check("gui.synaxis.dynamic_motor.field.companion_offset_z.value_tooltip".equals(translationKey(companionOffsetUi.valueTooltip().orElseThrow())),
			"Native companion value tooltip");
		var redstone = com.verr1.synaxis.foundation.redstone.RedstoneControlProxy.builder();
		controller.defineRedstone(redstone);
		check(redstone.build().size()==13,"Two axes, assembly and six anchor offset slots");
		for(String id:List.of("self_offset_x","self_offset_y","self_offset_z","yaw_offset_x","yaw_offset_y","yaw_offset_z"))
			check(elements.contains(id),"Anchor field "+id);

		StateSchema.Builder stateBuilder = StateSchema.builder();
		controller.defineState(stateBuilder);
		StateSchema state = stateBuilder.build();
		for (var key : List.of(ContraptionControllerBlockEntity.YAW_TARGET,
			ContraptionControllerBlockEntity.PITCH_TARGET,
			ContraptionControllerBlockEntity.YAW_ANGLE_MODE,
			ContraptionControllerBlockEntity.PITCH_ANGLE_MODE,
			ContraptionControllerBlockEntity.YAW_MOTION_MODE,
			ContraptionControllerBlockEntity.PITCH_MOTION_MODE,
			ContraptionControllerBlockEntity.YAW_SMOOTHING,
			ContraptionControllerBlockEntity.PITCH_SMOOTHING,
			ContraptionControllerBlockEntity.YAW_LOCKED,
			ContraptionControllerBlockEntity.PITCH_LOCKED,
			ContraptionControllerBlockEntity.CURRENT_YAW,
			ContraptionControllerBlockEntity.CURRENT_PITCH)) {
			check(state.field(key).isPresent(), "state field " + key.id());
		}

		check(state.require(ContraptionControllerBlockEntity.YAW_TARGET).editable(),
			"yaw target must be server-editable");
		boolean rejected = false;
		try {
			state.require(ContraptionControllerBlockEntity.YAW_SMOOTHING).validate(2.0);
		} catch (IllegalArgumentException expected) {
			rejected = true;
		}
		check(rejected, "out-of-range smoothing must be rejected by the server state schema");

		CommandRegistry commands = new CommandRegistry(controller);
		controller.defineCommands(commands);
		for (var key : List.of(ContraptionControllerBlockEntity.SET_YAW_TARGET,
			ContraptionControllerBlockEntity.SET_PITCH_TARGET,
			ContraptionControllerBlockEntity.SET_YAW_ANGLE_MODE,
			ContraptionControllerBlockEntity.SET_PITCH_ANGLE_MODE,
			ContraptionControllerBlockEntity.SET_YAW_MOTION_MODE,
			ContraptionControllerBlockEntity.SET_PITCH_MOTION_MODE,
			ContraptionControllerBlockEntity.SET_YAW_SMOOTHING,
			ContraptionControllerBlockEntity.SET_PITCH_SMOOTHING,
			ContraptionControllerBlockEntity.SET_YAW_LOCKED,
			ContraptionControllerBlockEntity.SET_PITCH_LOCKED,
			ContraptionControllerBlockEntity.ASSEMBLE_ACTION,
			ContraptionControllerBlockEntity.DISASSEMBLE_ACTION)) {
			check(commands.contains(key.id()), "command " + key.id());
		}
		check(!elements.contains("companion_offset_x"), "Merged structure offset controls");
		Field blockState = net.minecraft.world.level.block.entity.BlockEntity.class.getDeclaredField("blockState");
		blockState.setAccessible(true);
		blockState.set(controller, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		Field worldPosition = net.minecraft.world.level.block.entity.BlockEntity.class.getDeclaredField("worldPosition");
		worldPosition.setAccessible(true);
		worldPosition.set(controller, BlockPos.ZERO);

		double[] configured = {30, 0, 0, 0, 0, 0};
		setField(controller, "anchorOffsets", configured);
		check(!controller.offsetsWithinBellowsRange(0), "Zero disables bellows");
		AABB unassembledBounds = controller.getRenderBoundingBox();
		check(controller.anchorTranslation(0, 0).equals(Vec3.ZERO), "Unassembled anchor translation resets to zero");
		check(controller.offsetsWithinBellowsRange(16), "Unassembled bellows ignore the configured offset");
		configured[0] = -16.01;
		check(controller.anchorTranslation(0, 0).equals(Vec3.ZERO), "Unassembled anchor translation stays zero");
		check(unassembledBounds.equals(controller.getRenderBoundingBox()),
			"Unassembled render bounds ignore configured offsets");
		check(controller.offsetsWithinBellowsRange(16), "Unassembled bellows ignore an out-of-range offset");

		setField(controller, "contraptionId", java.util.UUID.randomUUID());
		check(controller.anchorTranslation(0, 0).x == -16.01, "Assembled controller reads the configured offset");
		configured[0] = 16;
		check(controller.anchorTranslation(0, 0).x == 16, "Offset edits apply without reassembly");
		check(controller.offsetsWithinBellowsRange(16), "Render threshold includes boundary");
		check(controller.getRenderBoundingBox().getXsize() > unassembledBounds.getXsize(),
			"Assembled render bounds include offsets");
		configured[0] = -16.01;
		check(!controller.offsetsWithinBellowsRange(16), "Absolute offset beyond threshold hides bellows");
		check(controller.offsetsWithinBellowsRange(256), "Client may raise render threshold");
		setField(controller, "contraptionId", null);
		check(controller.anchorTranslation(0, 0).equals(Vec3.ZERO), "Disassembly resets the anchor translation");
		check(controller.getRenderBoundingBox().equals(unassembledBounds),
			"Disassembly restores the unassembled render bounds");
		check(ContraptionControllerBlock.allowsEmptyHandUse(true,true,false), "Empty hands open controller UI");
		check(!ContraptionControllerBlock.allowsEmptyHandUse(false,true,false), "Held wrench must not open controller UI");
		check(!ContraptionControllerBlock.allowsEmptyHandUse(true,false,false), "Offhand item must not open controller UI");
		check(!ContraptionControllerBlock.allowsEmptyHandUse(true,true,true), "Relocation suppresses controller UI fallback");
		System.out.println("ControllerUiRegistration: native Synaxis anchor text, unassembled reset and assembled live offsets");
	}

	private static UiElementDef element(UiSchema schema, String id) {
		return schema.elements().stream().filter(element -> element.id().equals(id)).findFirst()
			.orElseThrow(() -> new AssertionError("missing UI element " + id));
	}

	private static String translationKey(Component component) {
		return component.getContents() instanceof TranslatableContents contents ? contents.getKey()
			: component.getString();
	}

	private static void setField(Object target, String name, Object value) throws Exception {
		Field field = ContraptionControllerBlockEntity.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

	private static ContraptionControllerBlockEntity allocateController() throws Exception {
		Field field = Unsafe.class.getDeclaredField("theUnsafe");
		field.setAccessible(true);
		Unsafe unsafe = (Unsafe) field.get(null);
		return (ContraptionControllerBlockEntity) unsafe.allocateInstance(ContraptionControllerBlockEntity.class);
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}
}
