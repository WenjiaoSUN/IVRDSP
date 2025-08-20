package Generator;
import NewGraph.GraphRelatedToGivenDepot;

import ColumnGe.MasterProblem;
import Instance.Instance;
import Instance.InstanceReader;
import Solution.DriverSchedule;
import Solution.SchedulesReader;
import Solution.Solution;
import Instance.Depot;

import java.io.IOException;
import java.util.ArrayList;


/**
 * This class considering all the depots
 * try to find those most minimum-reduced cost driver schedules
 * among all the generated mini-reduced cost driver schedules on given depot
 * */

public class SubPSolByLabelingForAllDepots {
    private Instance instance;
    private MasterProblem masterProblem;
    private double mostMinReducedCost;
    private int nbTotalGenerateLabels;
    private double totalDominanceTime;
    private long generaPathsTime = 0;


    private int nbDriverSchedulesWithMinReducedCost=0;


    public SubPSolByLabelingForAllDepots(Instance instance, MasterProblem masterProblem) {
        this.instance = instance;
        this.masterProblem = masterProblem;
        this.mostMinReducedCost = Double.MAX_VALUE;
    }


    //here we only generate the most min reduced cost trips among all minReducedTrips based on a given StartingTrip
    public ArrayList<DriverSchedule> genSchedulesFromAllStaDepots() {
        this.mostMinReducedCost = 0; // this need to be updated each iteration
        long startTime = System.currentTimeMillis();
        ArrayList<DriverSchedule> driverScheduleArrayList = new ArrayList<>();
        for (int p = 0; p < instance.getNbDepots(); p++) {
            Depot givenDepot = instance.getDepot(p);
            GraphRelatedToGivenDepot graphWithGivenDepot = new GraphRelatedToGivenDepot(this.instance, givenDepot);
           // MinReCostPathsGeneraOnGivenDepot minReCostPathsGeneraOnGivenDepot = new MinReCostPathsGeneraOnGivenDepot(graphWithGivenDepot, this.masterProblem);
            NegReCostPathsGeneraOnGivenDepot negReCostPathsGeneraOnGivenDepot= new NegReCostPathsGeneraOnGivenDepot(graphWithGivenDepot,this.masterProblem);
            ArrayList<DriverSchedule> driverSchedules = negReCostPathsGeneraOnGivenDepot.
                    generateMinReduCostScheOnGivenStDepot();
            nbTotalGenerateLabels=nbTotalGenerateLabels+ negReCostPathsGeneraOnGivenDepot.getNbLabelsOnGivenDepot();
            nbDriverSchedulesWithMinReducedCost=nbDriverSchedulesWithMinReducedCost+ negReCostPathsGeneraOnGivenDepot.getNbSchWithMinReduCost();
            totalDominanceTime=totalDominanceTime+ negReCostPathsGeneraOnGivenDepot.getDurOfDomInNanoSec();
            double minReducedCostBasedOnGivenTrip = negReCostPathsGeneraOnGivenDepot.getMinReducedCost();
            if (!driverSchedules.isEmpty()) {
                if (minReducedCostBasedOnGivenTrip <= mostMinReducedCost
                        && driverSchedules.size() != 0) {
                    mostMinReducedCost = minReducedCostBasedOnGivenTrip;
                    for (int s = 0; s < driverSchedules.size(); s++) {
                        DriverSchedule driverSchedule = driverSchedules.get(s);
                        driverScheduleArrayList.add(driverSchedule);
                    }
                }
            }
        }
        long endTime = System.currentTimeMillis();
        generaPathsTime = (endTime - startTime) / 1000;

        return driverScheduleArrayList;
    }

    public double getGenerateTime() {
        return generaPathsTime;
    }

    public double getMostMinReducedCost() {
        return mostMinReducedCost;
    }

    public int getNbTotalGenerateLabels(){
        return nbTotalGenerateLabels;
    }

    public double getTotalDominanceTime(){
        return totalDominanceTime;
    }

    public int getNbDriverSchedulesWithMinReducedCost(){
        return nbDriverSchedulesWithMinReducedCost;
    }

    @Override
    public String toString() {
        return "SubPSolByLabelingForAllDepots{" +
                "instance=" + instance +
                ", masterProblem=" + masterProblem +
                ", mostMinReducedCost=" + mostMinReducedCost +
                ", generaPathsTime=" + generaPathsTime +
                '}';
    }

    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips020_combPer0.1.txt");//test vehicle example
        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);
        SchedulesReader schedulesReader = new SchedulesReader("feaSol_nbCity05_Size180_Day1_nbTrips020_combPer0.1.txt", instance);

        Solution initialSchedules = schedulesReader.readFile();
        System.out.println(initialSchedules);
        System.out.println("initialColumns: " + initialSchedules.getDriverSchedules().size());

        MasterProblem masterProblem = new MasterProblem(instance, initialSchedules);
        masterProblem.solveRMPWithCplex();//这一步仅仅是看RMP的求解情况
        SubPSolByLabelingForAllDepots subPSolByLabelingForAllDepots = new SubPSolByLabelingForAllDepots(instance, masterProblem);
//        Schedules schedules = subPSolByLabelingForAllDepots.generateSchedulesWithMostMinReducedCostAmongAllStartingTrips();
        ArrayList<DriverSchedule> driverScheduleArrayList = subPSolByLabelingForAllDepots.genSchedulesFromAllStaDepots();
        System.out.println("all paths with the most miniReducedCost : " + driverScheduleArrayList);
        System.out.println(" the most mini reduced Cost is " + subPSolByLabelingForAllDepots.getMostMinReducedCost());// answer:-7972.0
        System.out.println(subPSolByLabelingForAllDepots.getGenerateTime() + "sec");
    }
}
