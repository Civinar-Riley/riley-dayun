package io.github.civinarriley.dayun;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.civinarriley.dayun.Drive.*;

@GameTestHolder(Dayun.ID)
@PrefixGameTestTemplate(false)
public class TerrainTests {
    @GameTest(template="ramp") public static void emptyContinuousSteps(GameTestHelper h) { hills(h,false,1); }
    @GameTest(template="ramp") public static void loadedContinuousSteps(GameTestHelper h) { hills(h,true,1); }
    @GameTest(template="ramp") public static void emptyTwoBlockRuns(GameTestHelper h) { hills(h,false,2); }
    @GameTest(template="ramp") public static void loadedTwoBlockRuns(GameTestHelper h) { hills(h,true,2); }
    @GameTest(template="ramp") public static void emptyThreeBlockRuns(GameTestHelper h) { hills(h,false,3); }
    @GameTest(template="ramp") public static void loadedThreeBlockRuns(GameTestHelper h) { hills(h,true,3); }
    @GameTest(template="ramp") public static void emptySlabSteps(GameTestHelper h) { hills(h,false,1,1); }
    @GameTest(template="ramp") public static void loadedSlabSteps(GameTestHelper h) { hills(h,true,1,1); }
    @GameTest(template="ramp") public static void emptyStairBlocks(GameTestHelper h) { hills(h,false,1,2); }
    @GameTest(template="ramp") public static void loadedStairBlocks(GameTestHelper h) { hills(h,true,1,2); }

    private static void hills(GameTestHelper h,boolean full,int run) {
        hills(h,full,run,0);
    }
    private static void hills(GameTestHelper h,boolean full,int run,int style) {
        var r=TruckTests.rig(h,h.makeMockPlayer(GameType.SURVIVAL));
        if (full) for (int i=0;i<162;i++) r.t().freight.cargo.setItem(i,TruckTests.crate(i));
        int steps=style==1?12:6;
        int top=16+steps*run, down=top+12, end=down+steps*run;
        for (int z=16;z<end;z++) {
            int units=z<top ? 1+(z-16)/run : z<down ? steps : steps-1-(z-down)/run;
            int height=style==1?units/2:units;
            for (int y=1;y<=height;y++) r.row(z,y,Blocks.STONE);
            if (style==1 && units%2!=0) r.row(z,height+1,Blocks.STONE_SLAB);
            if (style==2 && height>0 && (z<top || z>=down)) for (int x=-3;x<=3;x++)
                h.getLevel().setBlock(r.pad().offset(x,height,z),Blocks.STONE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING,z<top?Direction.SOUTH:Direction.NORTH),2);
        }
        boolean crest=false;
        for (int tick=0;tick<300 && r.t().getZ()<r.pad().getZ()+end+10;tick++) {
            r.drive(FORWARD,1);
            crest|=r.t().getY()==r.pad().getY()+7;
            h.assertTrue(!r.t().parked(),"continuous ascent stopped run="+run+" full="+full
                +(r.t().parked()?TruckTests.blockage(r.t(),1):""));
        }
        h.assertTrue(crest && r.t().getZ()>=r.pad().getZ()+end+10,"did not cross continuous hill");
        r.drive(PARK,45);
        h.assertTrue(r.t().parked() && r.t().getY()==r.pad().getY()+1,"failed to park beyond descent");
        r.drive(0,1);
        for (int tick=0;tick<550 && r.t().getZ()>r.pad().getZ()+12;tick++) {
            r.drive(REVERSE,1);
            h.assertTrue(!r.t().parked(),"reverse hill stopped run="+run+" full="+full
                +(r.t().parked()?TruckTests.blockage(r.t(),-1):""));
        }
        h.assertTrue(r.t().getZ()<=r.pad().getZ()+12 && r.t().health()==100 && r.t().load()==(full?162:0),
            "return trip failed or damaged truck/cargo");
        h.succeed();
    }
}
