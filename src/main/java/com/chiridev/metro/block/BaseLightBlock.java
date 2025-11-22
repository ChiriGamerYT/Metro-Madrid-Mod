package com.chiridev.metro.block;

import com.chiridev.metro.blockentity.LightBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class BaseLightBlock extends Block implements EntityBlock {

    public enum VisualState implements StringRepresentable {
        UNCONFIGURED("unconfigured"),
        OFF("off"),
        ON("on");

        private final String name;

        VisualState(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        @Override
        public String toString() {
            return this.name;
        }
    }

    public static final EnumProperty<VisualState> VISUAL_STATE =
            EnumProperty.create("visual_state", VisualState.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty INTENSITY = IntegerProperty.create("intensity", 0, 15);
    private static final VoxelShape NORTH_SOUTH_SHAPE = Block.box(3.5, 15, 0, 12.5, 16, 16);
    private static final VoxelShape EAST_WEST_SHAPE = Block.box(0, 15, 3.5, 16, 16, 12.5);
    private static final VoxelShape DEFAULT_SHAPE = NORTH_SOUTH_SHAPE;

    public BaseLightBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(
                this.stateDefinition.any()
                        .setValue(VISUAL_STATE, VisualState.UNCONFIGURED)
                        .setValue(FACING, Direction.NORTH)
                        .setValue(INTENSITY, 0)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VISUAL_STATE, FACING, INTENSITY);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return this.defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    private static VoxelShape shapeFor(Direction facing) {
        return switch (facing) {
            case EAST, WEST -> EAST_WEST_SHAPE;
            case NORTH, SOUTH -> NORTH_SOUTH_SHAPE;
            default -> DEFAULT_SHAPE;
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter worldIn, BlockPos pos, CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter worldIn, BlockPos pos, CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LightBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (lvl, pos, st, be) -> {
            if (be instanceof LightBlockEntity light) {
                light.serverTick();
            }
        };
    }

    /**
     * Nivel de luz emitida. Intentamos usar la info del BlockEntity (on/intensity).
     */
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        if (level instanceof Level world) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof LightBlockEntity lightBe) {
                if (!lightBe.isEnabled()) return 0;
                return lightBe.isOn() ? lightBe.getIntensity() : 0;
            }
        }

        // Fallback: según el estado visual
        VisualState vs = state.getValue(VISUAL_STATE);
        if (vs == VisualState.ON) {
            return 15;
        }
        return 0;
    }
}
