package com.chiridev.metro.block;

import com.chiridev.metro.blockentity.OperatorButtonBlockEntity;
import com.chiridev.metro.item.OperatorKeyItem;
import com.chiridev.metro.registry.ModBlockEntities;
import com.chiridev.metro.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class OperatorButtonBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty AXIS_X = BooleanProperty.create("axis_x");
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    // 2px de grosor, pegado a la cara correspondiente
    private static final VoxelShape SHAPE_UP = Shapes.box(3f / 16f, 14f / 16f, 3f / 16f, 13f / 16f, 16f / 16f, 13f / 16f);
    private static final VoxelShape SHAPE_DOWN = Shapes.box(3f / 16f, 0f, 3f / 16f, 13f / 16f, 2f / 16f, 13f / 16f);
    private static final VoxelShape SHAPE_NORTH = Shapes.box(3f / 16f, 3f / 16f, 0f, 13f / 16f, 13f / 16f, 2f / 16f);
    private static final VoxelShape SHAPE_SOUTH = Shapes.box(3f / 16f, 3f / 16f, 14f / 16f, 13f / 16f, 13f / 16f, 16f / 16f);
    private static final VoxelShape SHAPE_WEST = Shapes.box(0f, 3f / 16f, 3f / 16f, 2f / 16f, 13f / 16f, 13f / 16f);
    private static final VoxelShape SHAPE_EAST = Shapes.box(14f / 16f, 3f / 16f, 3f / 16f, 16f / 16f, 13f / 16f, 13f / 16f);

    public OperatorButtonBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.UP)
                .setValue(AXIS_X, false)
                .setValue(PRESSED, false)
                .setValue(LIT, false));
    }

    @Override
    public InteractionResult use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof OperatorButtonBlockEntity btn)) return InteractionResult.PASS;
        if (!btn.isConfigured()) return InteractionResult.PASS;

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean mainKey = main.getItem() instanceof OperatorKeyItem && OperatorKeyItem.canUse(player, main);
        boolean offKey = off.getItem() instanceof OperatorKeyItem && OperatorKeyItem.canUse(player, off);
        boolean hasKey = mainKey || offKey;

        if (!hasKey) {
            player.displayClientMessage(Component.translatable("message.metromadrid.operator_button.admin"), true);
            world.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS;
        }

        btn.startPress(20);
        btn.startLight(20);

        BlockState newState = state;
        if (!state.getValue(PRESSED)) {
            newState = newState.setValue(PRESSED, true);
        }
        if (!state.getValue(LIT)) {
            newState = newState.setValue(LIT, true);
        }
        if (newState != state) {
            world.setBlock(pos, newState, Block.UPDATE_ALL);
        }

        world.playSound(null, pos, ModSounds.CARD_ACCEPT, SoundSource.BLOCKS, 1.0f, 1.0f);
        btn.trigger();
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OperatorButtonBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter world, BlockPos pos, CollisionContext context) {
        Direction dir = state.getValue(FACING);
        return switch (dir) {
            case DOWN -> SHAPE_DOWN;
            case NORTH -> SHAPE_NORTH;
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            case UP -> SHAPE_UP;
        };
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        Direction dir = ctx.getNearestLookingDirection();
        boolean axisX = ctx.getHorizontalDirection().getAxis() == Direction.Axis.X;
        if (dir.getAxis().isHorizontal()) {
            axisX = dir.getAxis() == Direction.Axis.X;
        }
        return this.defaultBlockState()
                .setValue(FACING, dir)
                .setValue(AXIS_X, axisX)
                .setValue(PRESSED, false)
                .setValue(LIT, false);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AXIS_X, PRESSED, LIT);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.OPERATOR_BUTTON_BLOCK_ENTITY,
                level.isClientSide ? OperatorButtonBlock::clientTick : OperatorButtonBlock::serverTick);
    }

    private static void serverTick(Level level, BlockPos pos, BlockState state, OperatorButtonBlockEntity be) {
        boolean changed = false;

        if (!be.isConfigured()) {
            if (state.getValue(LIT)) {
                state = state.setValue(LIT, false);
                changed = true;
            }
            if (level.getGameTime() % 10 == 0) {
                state = state.cycle(PRESSED);
                changed = true;
            }
        } else {
            if (be.tickPress() && state.getValue(PRESSED)) {
                state = state.setValue(PRESSED, false);
                changed = true;
            }
            if (!be.isPressActive() && state.getValue(PRESSED)) {
                state = state.setValue(PRESSED, false);
                changed = true;
            }
            if (be.tickLight() && state.getValue(LIT)) {
                state = state.setValue(LIT, false);
                changed = true;
            }
            if (!be.isLightActive() && state.getValue(LIT)) {
                state = state.setValue(LIT, false);
                changed = true;
            }
        }

        com.chiridev.metro.web.BlockTracker.updateButton(be);
        if (changed) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
    }

    private static void clientTick(Level level, BlockPos pos, BlockState state, OperatorButtonBlockEntity be) {
        if (!be.isConfigured()) return;
        if (level.getGameTime() % 4 != 0) return;

        var players = level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(3.5),
                p -> (p.getMainHandItem().getItem() instanceof OperatorKeyItem)
                        || (p.getOffhandItem().getItem() instanceof OperatorKeyItem));
        if (players.isEmpty()) return;

        var rnd = level.random;
        for (int i = 0; i < 6; i++) {
            double ox = 0.15 + rnd.nextDouble() * 0.7;
            double oy = 0.05 + rnd.nextDouble() * 0.9;
            double oz = 0.15 + rnd.nextDouble() * 0.7;
            double vx = (rnd.nextDouble() - 0.5) * 0.01;
            double vy = 0.01 + rnd.nextDouble() * 0.01;
            double vz = (rnd.nextDouble() - 0.5) * 0.01;
            level.addParticle(net.minecraft.core.particles.ParticleTypes.GLOW,
                    pos.getX() + ox, pos.getY() + oy, pos.getZ() + oz,
                    vx, vy, vz);
        }
    }
}
