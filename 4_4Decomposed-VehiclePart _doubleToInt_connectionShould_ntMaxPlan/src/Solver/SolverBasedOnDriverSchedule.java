package Solver;

import ilog.concert.*;
import ilog.cplex.IloCplex;
import Instance.Vehicle;
import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;
import Instance.Depot;
import Instance.Driver;
import Solution.PathForVehicle;
import Solution.Solution;
import Solution.Schedules;
import Solution.DriverSchedule;
import Solution.SchedulesReader;
import Solution.PathForDriver;
import Solution.TripWithDriveInfos;
import Instance.ConflictTripGraph;

import java.io.*;

import java.util.ArrayList;
import java.util.HashSet;

public class SolverBasedOnDriverSchedule {
    private Instance instance;
    private IloCplex cplex;
    private IloNumVar[] varVehicleUse;

    private IloNumVar[] varDriverUse;
    //-------------------------------------------------------
    private IloNumVar[][] varVehicleSourceDepotArc;

    private IloNumVar[][] varVehicleDepotSinkArc;

    private IloNumVar[][] varDriverSourceDepotArc;

    private IloNumVar[][] varDriverDepotSinkArc;
    //-------------------------------------------------------
    private IloNumVar[][][] varVehicleArc; //here is the vehicle variable
    private IloNumVar[][][] varDriverArc; //here is the variable x d i j
    private IloNumVar[][] varDriving; //here is the variable o i d
    private IloNumVar[][] varLeading; // here is the variable l v i
    private IloNumVar[][][] varChangeOver; // here is the variable y d i j describe whether the driver leaving his own place to other place
    private int nbVehicle;
    private int nbDriver;
    private int nbTrip;
    private int nbNodes;  // what is this nbNodes For? give all the vehicle a starting and ending node.....if not use this, what would happen?
    private int nbDepot;
    private double timeInMilliSec;
    private double lowerBound;
    private double upperBound;

    private String warmStartFilePath;
    //warmStartFilePath;

    private boolean whetherSolveRelaxationProblem;

    private Schedules schedules;

    private boolean whetherConsiderChangeOverInModel;


    public SolverBasedOnDriverSchedule(Instance instance) throws IloException {
        this.instance = instance;
        this.nbVehicle = instance.getMaxNbVehicleAvailable();
        this.nbDriver = instance.getMaxNbDriverAvailable();
        this.nbTrip = instance.getNbTrips();
        this.nbDepot = instance.getNbDepots();
        this.nbNodes = nbTrip + 2 * nbDepot;  //this is to avoid the path become a circle
        this.warmStartFilePath = null;
        this.whetherSolveRelaxationProblem = false;
        this.whetherConsiderChangeOverInModel = true;
    }

    public SolverBasedOnDriverSchedule(Instance instance, String warmStartFilePath, Boolean whetherSolveRelaxationProblem) throws IloException {
        this(instance);
        this.warmStartFilePath = warmStartFilePath;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
    }

    public SolverBasedOnDriverSchedule(Instance instance, Schedules schedules, String warmStartFilePath, Boolean whetherSolveRelaxationProblem) throws IloException {
        this(instance);
        this.schedules = schedules;
        this.warmStartFilePath = warmStartFilePath;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
    }

    public SolverBasedOnDriverSchedule(Instance instance, Schedules schedules, String warmStartFilePath, Boolean whetherSolveRelaxationProblem, boolean whetherConsiderChangeOverInModel) throws IloException {
        this(instance);
        this.schedules = schedules;
        this.warmStartFilePath = warmStartFilePath;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
        this.whetherConsiderChangeOverInModel = whetherConsiderChangeOverInModel;
    }

    public SolverBasedOnDriverSchedule(Instance instance, Schedules schedules, Boolean whetherSolveRelaxationProblem) throws IloException {
        this(instance);
        this.schedules = schedules;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
    }

    public SolverBasedOnDriverSchedule(Instance instance, Schedules schedules, Boolean whetherSolveRelaxationProblem, boolean whetherConsiderChangeOverInModel) throws IloException {
        this(instance);
        this.schedules = schedules;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
        this.whetherConsiderChangeOverInModel = whetherConsiderChangeOverInModel;
    }

    public Solution solveWithCplex() {
        int numVars;
        // Get the number of constraints
        int numConstraints;

        try {
            //********Change on 2024. 5.28 limit nbVehicle not exceed the size of the first solution of schedule size, it shouldnt be added because, this will lead to infeasible

            //******** the above code is limit the number of vehicle no longer the max available vehicle

            cplex = new IloCplex();
            defineDecisionVariables();//____________________this we update
            defineObjectiveFunction();

            //order Constraint
            cnstForVehicleUseOrder();
            //------------------------------------below this is new
            cnstRelationshipOfVehicleUseAndSourceDepot(); //（2）
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc(); //（3）****
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc(); //（4）
            cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc(); //（5）*****
            //--------------------------------------up this is new
            cnstVehicleFlowConstraintForTrip();//(6) Vehicle flow constraint for trip
            cnstNbVehicleInTrip(); //constraint (7)
            cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime();//(29)
            cnstChangeOverDuringDriverShortConnectionTime();//(31)

            if (this.whetherConsiderChangeOverInModel) {
                cnstOnlyOnePersonBeDrivingStatus();//(18)
                cnstDrivingTime();//(19)
                cnstOneLeadingVehicleInCombTrip();//constraint (8)
                cnstRelationshipOfVehicleLeadingAndTripArc();//constraint (9)
                //CASE1: constraints including recognize the changeover
                cnstDrivingAndArc();
                cnstWorkStatusFirst();//(24)
                cnstWorkStatusSecond();//(25)
                cnstChangeVehicleBetweenNormalTrips();//(26) MODIFI0618
                cnstChangeVehicleFromNormalToCombinedTrips();//(27)

                cnstChangeVehicleFromCombinedToCombinedTrips();//(28)
                cnstChangeOverDuringCombineToCombineWhenNotSuccessiveToVehicle();//Add0618
                cnstChangeVehicleFromCombinedToCombinedTripsCorrespoindingVerLeadingOrder();//Add0619
                cnstVehicleChangeFromCombinedToNormalTrip();//(30)

                cnstChangeOverDuringDriverShortConnectionTime();//(31)

            }
            // 5. export the model
            cplex.exportModel("modelOfRoutingAndScheduling.lp");
            cplex.setParam(IloCplex.Param.TimeLimit, 3600);//  limit the time is 12 hour 43200 or 1 hour 3600
            cplex.setParam(IloCplex.Param.Threads, 1);
            cplex.setParam(IloCplex.Param.MIP.Tolerances.MIPGap, 1e-04);
//            cplex.setParam(IloCplex.Param.Parallel, 1);
//            cplex.setParam(IloCplex.Param.MIP.Strategy.VariableSelect, 4);//try a less expensive variable selection strategy pseudo reduced costs.
            cplex.setParam(IloCplex.Param.Emphasis.MIP, 1);//this emphasize feasibility over optimality
//            // Enable solution pool
//            cplex.setParam(IloCplex.Param.MIP.Pool.Capacity, 1); // Set solution pool capacity to 1
//
//            // Set relative gap for the solution pool (optional)
//            cplex.setParam(IloCplex.Param.MIP.Pool.RelGap, 0.01); // Stop after finding the first feasible solution

            // ----------------------------------------------here is for the warm start
            // Create a warm start according to a solution file
            if (this.warmStartFilePath != null && this.whetherSolveRelaxationProblem == false) {
                addWarmStartBeforeSolve(warmStartFilePath);
            }
            // ----------------------------------------------here is after the warm start


            // 6. solve
            numVars = cplex.getNcols();
            numConstraints = cplex.getNrows();
            System.out.println("nbVars: " + numVars);
            System.out.println("nbConstraints: " + numConstraints);
            long startTime = System.currentTimeMillis();

            if (cplex.solve()) {
                this.timeInMilliSec = (int) (System.currentTimeMillis() - startTime);
                this.lowerBound = this.cplex.getBestObjValue();  //getBestObjValue will give the low bound
                this.upperBound = this.cplex.getObjValue();
                System.out.println("problem solved !");
                if (this.whetherSolveRelaxationProblem == false) {
                    printSolutionAfterSolve();
                    return getSolutionFromCplex();
                } else {
                    return null;
                }
            } else {
                System.out.println(cplex.getStatus());
                this.timeInMilliSec = (int) (System.currentTimeMillis() - startTime);
                this.lowerBound = 0;
                this.upperBound = Integer.MAX_VALUE;
                return null;
            }
        } catch (IloException e) {
            System.out.println("exception");
            e.printStackTrace();
            System.exit(-1);
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        this.cplex.close();
        this.cplex.end();
        return null;

    }


    private void addWarmStartBeforeSolve(String warmStartFilePath_ForSecondPhase) throws IOException, IloException {
        if (warmStartFilePath_ForSecondPhase != null) {
            File warmStartFile = new File(warmStartFilePath_ForSecondPhase);
            ArrayList<IloNumVar> startVar = new ArrayList<>();
            ArrayList<Integer> startValue = new ArrayList<>();
            try {
                FileReader fileReader = new FileReader(warmStartFile);
                BufferedReader bufferedReader = new BufferedReader(fileReader);
                String line = bufferedReader.readLine(); //
                while (line.startsWith("//") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }

                line = bufferedReader.readLine();// 缓存了 the instance information

                while (line.startsWith("//") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }

                line = bufferedReader.readLine();// 缓存了nb vehicle information

                while (line.startsWith("//") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }

                line = bufferedReader.readLine();//nbDriver but do nothing just for skipping this line


                while (line.startsWith("//") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }
                line = bufferedReader.readLine();//
//                System.out.println("check the line now"+ line);

                while (line.startsWith("//") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }
                int index = 0;
                int idVehicle = 0;
                while (line != null && line.startsWith("vehicle")) {
                    String[] values;
                    values = line.split(" ");
                    int nbTripsPerformedByVehicle = Integer.valueOf(values[2]);
                    //System.out.println("nb Trips performed by vehicle_"+idVehicle+" is: "+nbTripsPerformedByVehicle);
                    for (int i = 0; i < nbTripsPerformedByVehicle - 1; i++) {
                        int idFTrip = Integer.valueOf(values[i + 4]);
                        int idSTrip = Integer.valueOf(values[i + 5]);
                        startVar.add(index, varVehicleArc[idVehicle][idFTrip][idSTrip]);
                        startValue.add(index, 1);
                        //System.out.println("varVehicleARC" + varVehicleArc[idVehicle][idFTrip][idSTrip]);
                        index++;
                    }
                    startVar.add(index, varVehicleUse[idVehicle]);
                    startValue.add(index, 1);
                    line = bufferedReader.readLine();
                    index++;
                    idVehicle++;
                }

                while (line.startsWith("//") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }

                int idDriver = 0;
                while (line != null && line.startsWith("driver")) {
//                    String[] values;
//                    values= line.split(" ");
//                    int nbTripsPerformedDriver=Integer.valueOf(values[2]);
//                    // because in the second phase driver arc information is fixed, dont set arc only set status
//                    //System.out.println("now for driver status:");
//                    int indexForWhetherDriving=5;
//                    int indexForTrip=4;
//                    for(int k=0; k<nbTripsPerformedDriver; k++){
//                        boolean whetherDriving=Boolean.valueOf(values[indexForWhetherDriving]);
//                        startVar.add(index, varDriving[idDriver][indexForTrip]);
//                        System.out.println("we set the status for "+varDriving[idDriver][Integer.valueOf(values[indexForTrip])]);
//                        if(whetherDriving) {
//                            startValue.add(index, 1);
//                        }else {
//                            startValue.add(index, 0);
//                        }
//
//                        index++;
//                        indexForWhetherDriving=indexForWhetherDriving+2;
//                        indexForTrip=indexForTrip+2;
//                    }
                    line = bufferedReader.readLine();
                    idDriver++;

                }

//                while (line!=null) {
//                    while (line.startsWith("//") || line.isEmpty()) {
//                        line = bufferedReader.readLine();// read the line : // combine part
//                    }
//                }
//
//                while(line!=null&& line.startsWith("combine")){
//                    String[] values;
//                    values= line.split(" ");
//                    int idCombinedTrip=Integer.valueOf(values[1]);
//                    int idLeadingVehicle=Integer.valueOf(values[3]);
//                    startVar.add(index, varLeading[idLeadingVehicle][idCombinedTrip]);
//                    //System.out.println("combined vehicle part for leading"+ varLeading[idLeadingVehicle][idCombinedTrip]);
//                    startValue.add(index, 1);
//                    index++;
//                    line= bufferedReader.readLine();
//
//                }
                fileReader.close();
                bufferedReader.close();
                IloNumVar[] vars = new IloNumVar[startVar.size()];
                double[] vals = new double[startValue.size()];
                for (int i = 0; i < startVar.size(); i++) {
                    vars[i] = startVar.get(i);
                }
                for (int i = 0; i < startValue.size(); i++) {
                    vals[i] = startValue.get(i);
                }
                cplex.addMIPStart(vars, vals);
            } catch (IOException e) {
                throw new RuntimeException(e);
            } catch (IloException e) {
                throw new RuntimeException(e);
            }


        }

    }


    private void printSolutionAfterSolve() throws IloException {
        // 7. print
        System.out.println("The mini cost of routing and scheduling is " + cplex.getObjValue());
        for (int v = 0; v < nbVehicle; v++) {
            if (cplex.getValue(varVehicleUse[v]) > 0.9999) {
                //System.out.println("vehicle" + v + " is used in the planing");
            }
        }
        for (int v = 0; v < nbVehicle; v++) {
            Vehicle vehicle = instance.getVehicle(v);
            for (int k = 0; k < instance.getNbDepots(); k++) {
                Depot depot = instance.getDepot(k);

                if (cplex.getValue(varVehicleSourceDepotArc[v][k]) > 0.99) {
                    // System.out.println("vehicle" + v + "_source_" + depot.getIndexOfDepotAsStartingPoint() + "=1.0");
                }
                if (cplex.getValue(varVehicleDepotSinkArc[v][k]) > 0.9999) {
                    // System.out.println("vehicle" + v + "_" + depot.getIndexOfDepotAsEndingPoint() + "_sink=1.0");
                }
            }
            for (int i = 0; i < nbTrip; i++) {
                if (instance.whetherVehicleCanStartWithTrip( i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.9999) {
                                //System.out.println("vehicle" + v + "_" + depot.getIndexOfDepotAsStartingPoint() + "_" + i + "=1.0");
                            }
                        }
                    }
                }

                if (instance.whetherVehicleCanEndAtTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varVehicleArc[v][i][depot.getIndexOfDepotAsEndingPoint()]) == 1) {
                                //System.out.println("vehicle" + v + "_" + i + "_" + depot.getIndexOfDepotAsEndingPoint() + "=1.0");
                            }
                        }
                    }
                }

                for (int j = 0; j < nbTrip; j++) {
                    //check whether there is arc before let cplex get the value
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {//here pay attention: if the value is not less than infinitive, then we couldn't get the value of this variable, because it is not show up in the model
                            // System.out.println("trip_"+i+"trip_"+j);
                            if (cplex.getValue(varVehicleArc[v][i][j]) > 0.999) {
                                // System.out.println("vehicle" + v + "_" + i + "_" + j + "=" + cplex.getValue(varVehicleArc[v][i][j]));
                            }

                        }
                    }

                }
            }
        }

        // here is to print out the changeover of due to the changing status
        if (this.whetherConsiderChangeOverInModel) {

            int nbChangeoverTime=0;
            //Case1: Print all the variable value including the changeoverCost
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) <= instance.getMaxPlanTime()) {
                            for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
                                if (this.schedules.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                    if (cplex.getValue(varChangeOver[d][i][j]) > 0.9999) {
                                        nbChangeoverTime++;
                                        System.out.println("Changeover_" + d + "_" + i + "_" + j + " value is " + cplex.getValue(varChangeOver[d][i][j]));
                                    }
                                }
                            }
//                }
                        }
                    }
                }
            }
            System.out.println("nbChangeover in the constraints:"+ nbChangeoverTime);
        }//else{
        //Case2: print nothing
        //}
        //change0529 leading variable will not be print
        // here is to print out which vehicle is leading during the combine part
        if (this.whetherConsiderChangeOverInModel) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {
                            if (instance.getTrip(i).getNbVehicleNeed() > 1) {
                                for (int v = 0; v < nbVehicle; v++) {
                                    Vehicle vehicle = instance.getVehicle(v);
                                    if (cplex.getValue(varVehicleArc[v][i][j]) > 0.9999) {
                                        if (cplex.getValue(varLeading[v][i]) > 0.9999) {
                                            System.out.println("vehicle" + "_" + v + " leading Trip" + "_" + i);
                                        }
                                    }
                                }
                            }

                        }
                    }

                }

            }
        }
        if (this.whetherConsiderChangeOverInModel) {
            //Here is to print out which driver is driving the trip
            for (int d = 0; d < schedules.getSchedules().size(); d++) {
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
                for (int i = 0; i < driverSchedule.getSchedule().size(); i++) {
                    int idTrip = driverSchedule.getSchedule().get(i).getIdOfTrip();
                    if (cplex.getValue(varDriving[d][idTrip]) > 0.9999) {
                        // System.out.println("driver _"+d+ "is in operating status in trip_" +idTrip);
                    }
                }
            }
        }

    }

    public void fixedConflictTrip() throws IloException {
        Trip tripWithMaxNbConflict = this.instance.getTripWithMaxConflict();
        ArrayList<Trip> conflictTrips = this.instance.getConflictTrips(tripWithMaxNbConflict);
        conflictTrips.add(tripWithMaxNbConflict);
       //获得不同的conflictTrips集合中，这其实是conflictGraph中的点
        conflictTrips.add(tripWithMaxNbConflict);

        //

        ConflictTripGraph conflictTripGraph = new ConflictTripGraph(instance);

        // Add trips to the graph
        // conflictTripGraph.addNode(trip1);
        // conflictTripGraph.addNode(trip2);
        // ... add more nodes

        // Get conflict trips and add conflict edges


        conflictTripGraph.addConflictEdges(conflictTrips);

        // Find and print the maximum conflict clique
        int maxSize = (int)0.4*conflictTrips.size(); // Set the initial size limit
        ArrayList<Trip> maxConflictClique = conflictTripGraph.findMaxConflictClique(maxSize);
//        System.out.println("Maximum Conflict Clique:"+maxConflictClique);
//        for (Trip trip : maxConflictClique) {
//            System.out.println(trip);
//        }
        System.out.println("trip with maxConflict" + maxConflictClique);

        int nbVehicleAssigned = 1;

        varVehicleUse[nbVehicleAssigned].setLB(1);
        varVehicleUse[nbVehicleAssigned].setUB(1);
        for (int c = 0; c < maxConflictClique.size(); c++) {
            Trip trip = maxConflictClique.get(c);
            for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
                if (driverSchedule.whetherTripPresent(trip.getIdOfTrip())) {
                    for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                        Trip tripInSchedule = driverSchedule.getSchedule().get(t);
                        if (tripInSchedule.equals(trip)) {
                            if(t-1>0){
                                int idPrevious=driverSchedule.getSchedule().get(t-1).getIdOfTrip();
                                if(instance.getConnectionTime(idPrevious,trip.getIdOfTrip())<instance.getShortConnectionTimeForDriver()) {
                                    varVehicleArc[nbVehicleAssigned][idPrevious][trip.getIdOfTrip()].setLB(1);
                                    varVehicleArc[nbVehicleAssigned][idPrevious][trip.getIdOfTrip()].setUB(1);
                                    System.out.println("fixed variable " + varVehicleArc[nbVehicleAssigned][idPrevious][trip.getIdOfTrip()]);
                                }


                            }
                            if (t + 1 < driverSchedule.getSchedule().size()) {
                                int idFollow = driverSchedule.getSchedule().get(t + 1).getIdOfTrip();
                                if(instance.getConnectionTime(trip.getIdOfTrip(),idFollow)<instance.getShortConnectionTimeForDriver()) {
                                    varVehicleArc[nbVehicleAssigned][trip.getIdOfTrip()][idFollow].setLB(1);
                                    varVehicleArc[nbVehicleAssigned][trip.getIdOfTrip()][idFollow].setUB(1);
                                    System.out.println("fixed variable " + varVehicleArc[nbVehicleAssigned][trip.getIdOfTrip()][idFollow]);
                                }

                            }
                        }
                    }
                }


            }
            nbVehicleAssigned++;
        }


    }

    public void extraCnstFixedVariable() throws IloException {
        //here we assign the vehicle according to the conflict short connection
        int nbSchedulesAssignedToAVehicle = 0;
        int flag = 0;
        int limtNbFixed = (int) (0.5 * this.schedules.getSchedules().size());
        System.out.println("nbVehicle fixed limit " + limtNbFixed);
        HashSet<DriverSchedule> driverSchedulesAssigned = new HashSet<>();
        HashSet<Trip> tripsAssignedVehicle = new HashSet<>();

//        //获得不同的driverSchedule 中的所有的shortConnection, 都放入arcs集合中，这其实是conflictArcGraph中的点
//        ArrayList<ShortConnectionArcInSchedule> allShortConnectionArcs = new ArrayList<>();
//
//        for (int s = 0; s < schedules.getSchedules().size(); s++) {
//            DriverSchedule driverSchedule = schedules.getSchedules().get(s);
//            ArrayList<ShortConnectionArcInSchedule> shortConnectionArcSetInSchedule_s = new ArrayList<>();
//            shortConnectionArcSetInSchedule_s = driverSchedule.getShortConnectionArcs();
//            for (int c = 0; c < shortConnectionArcSetInSchedule_s.size(); c++) {
//                ShortConnectionArcInSchedule shortConnectionArcInSchedule = shortConnectionArcSetInSchedule_s.get(c);
//                allShortConnectionArcs.add(shortConnectionArcInSchedule);
//            }
//        }
//
//        // 添加短连接弧对象到图中
//        ConflictShortConnectionGraph graph = new ConflictShortConnectionGraph(schedules);
//        for (int a = 0; a < allShortConnectionArcs.size(); a++) {
//            ShortConnectionArcInSchedule shortConnectionArcInSchedule = allShortConnectionArcs.get(a);
//            graph.addNode(shortConnectionArcInSchedule);
//        }
//        // 添加冲突关系
//        ArrayList<ShortConnectionArcInSchedule> nodesOfAllShortConnection = allShortConnectionArcs;
//        graph.addConflictEdges(nodesOfAllShortConnection);
//
//        // 寻找最大冲突团
//        ArrayList<ShortConnectionArcInSchedule> maxClique = graph.findMaxConflictClique(12);
//        // 输出最大冲突团
//        System.out.println("Max Conflict Clique:");
//        for (ShortConnectionArcInSchedule arc : maxClique) {
//            System.out.println(arc);
//            int idTrip_unassigned1= arc.getIdOfFirstTrip();
//            int idTrip_unassigned2= arc.getIdOfSecondTrip();
//            varVehicleUse[nbSchedulesAssignedToAVehicle].setLB(1);
//            varVehicleUse[nbSchedulesAssignedToAVehicle].setUB(1);
//            varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned1][idTrip_unassigned2].setLB(1);
//            varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned1][idTrip_unassigned2].setUB(1);
//            tripsAssignedVehicle.add(instance.getTrip(idTrip_unassigned1));
//            tripsAssignedVehicle.add(instance.getTrip(idTrip_unassigned2));
//            nbSchedulesAssignedToAVehicle++;
//            System.out.println("fixed variable " + varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned1][idTrip_unassigned2]);
//        }

        // start here is the second round of setting common combined trip in a short connection; if previous didn't assigned
        int nbDriverShortConnectionSchedule = 0;
        int nbTripWithAllDrivng = 0;
        for (int dd = 0; dd < this.schedules.getSchedules().size(); dd++) {
            DriverSchedule unsignedInFirstRoundSchedule = this.schedules.getSchedules().get(dd);

//            if (nbSchedulesAssignedToAVehicle < limtNbFixed) {
            boolean whetherAssigned = false;
            if (!driverSchedulesAssigned.contains(unsignedInFirstRoundSchedule)) {
                // now start to the  round of setting
                boolean whetherHaveShortConnection = unsignedInFirstRoundSchedule.whetherHaveAnyShortConnection();
                if (whetherHaveShortConnection) {
                    nbDriverShortConnectionSchedule++;
                    //if there is a short connection, but in a common trip with other schedules and in the fist round it not be assinged,
                    // then we start to assigned a new vehicle
                    for (int t = 0; t < unsignedInFirstRoundSchedule.getMaxLengthFixedWhenThereAreShortConnectionsInside() - 1; t++) {
                        Trip trip_unassigned_1 = unsignedInFirstRoundSchedule.getSchedule().get(t);
                        int idTrip_unassigned1 = trip_unassigned_1.getIdOfTrip();
                        Trip trip_unassigned_2 = unsignedInFirstRoundSchedule.getSchedule().get(t + 1);
                        int idTrip_unassigned2 = trip_unassigned_2.getIdOfTrip();

                        boolean whetherCombineTripInShortConnectionUnassignedSchedule1 = unsignedInFirstRoundSchedule.whetherTripBelongToShortConnectionToACombinedTrip(idTrip_unassigned1);
                        boolean whetherCombineTripInShortConnectionUnassignedSchedule2 = unsignedInFirstRoundSchedule.whetherTripBelongToShortConnectionToACombinedTrip(idTrip_unassigned2);
                        if (whetherCombineTripInShortConnectionUnassignedSchedule1
                                && whetherCombineTripInShortConnectionUnassignedSchedule2
                                && instance.getConnectionTime(idTrip_unassigned1, idTrip_unassigned2) <= instance.getShortConnectionTimeForDriver()
                        ) {
                            System.out.println("whether trip is a combine trip and belong to a short connection in schedule " + unsignedInFirstRoundSchedule.getIdOfDriver()
                                    + "trip_" + trip_unassigned_1.getIdOfTrip() + "trip_" + trip_unassigned_2.getIdOfTrip());

                            int nbVehicleOnF = 0;
                            int nbVehicleOnS = 0;

                            for (int od = 0; od < this.schedules.getSchedules().size(); od++) {
                                if (od != dd) {
                                    //find the common trip, check whether it is a combined tirp in a short connneciton;
                                    // if it is a combine tirp, but no any vehicle assinged, then i should assigned
                                    DriverSchedule otherDriverSchedule = this.schedules.getSchedules().get(od);
                                    boolean whetherFInOtherShort = otherDriverSchedule.whetherTripBelongToAShortConnectionInCurrentSchedule(idTrip_unassigned1);
                                    boolean whetherSInOtherShort = otherDriverSchedule.whetherTripBelongToAShortConnectionInCurrentSchedule(idTrip_unassigned2);
                                    if (whetherFInOtherShort == false && whetherSInOtherShort == false) {
                                        for (Trip tripAssigned : tripsAssignedVehicle) {
                                            if (idTrip_unassigned1 == tripAssigned.getIdOfTrip()) {// previous shift consider this trip
                                                nbVehicleOnF++;
                                            }
                                            if (idTrip_unassigned2 == tripAssigned.getIdOfTrip()) {
                                                nbVehicleOnS++;
                                            }
                                        }


                                    }
                                }

                            }

                            if (nbVehicleOnF == 0 && nbVehicleOnS == 0) {
                                System.out.println("Second round: now after filter fixed variable v_" + nbSchedulesAssignedToAVehicle + "_" + idTrip_unassigned1 + "_" + idTrip_unassigned2);
                                whetherAssigned = true;

                            }

                            if (whetherAssigned) {
                                varVehicleUse[nbSchedulesAssignedToAVehicle].setLB(1);
                                varVehicleUse[nbSchedulesAssignedToAVehicle].setUB(1);
                                for (int a = 0; a < unsignedInFirstRoundSchedule.getMaxLengthFixedWhenThereAreShortConnectionsInside() - 1; a++) {
//                                        int idTrip_unassigned1 = unsignedInFirstRoundSchedule.getSchedule().get(a).getIdOfTrip();
//                                        int idTrip_unassigned2 = unsignedInFirstRoundSchedule.getSchedule().get(a + 1).getIdOfTrip();
                                    varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned1][idTrip_unassigned2].setLB(1);
                                    varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned1][idTrip_unassigned2].setUB(1);
                                    tripsAssignedVehicle.add(instance.getTrip(idTrip_unassigned1));
                                    tripsAssignedVehicle.add(instance.getTrip(idTrip_unassigned2));
                                    System.out.println("fixed variable " + varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned1][idTrip_unassigned2]);


                                    if (t > 0) {
                                        Trip previousTrip = unsignedInFirstRoundSchedule.getSchedule().get(t - 1);
                                        int idPrevious = previousTrip.getIdOfTrip();
                                        varVehicleArc[nbSchedulesAssignedToAVehicle][idPrevious][idTrip_unassigned1].setLB(1);
                                        tripsAssignedVehicle.add(instance.getTrip(idPrevious));
                                        System.out.println("fixed variable " + varVehicleArc[nbSchedulesAssignedToAVehicle][idPrevious][idTrip_unassigned1]);
                                    }

                                    if (t + 2 <= unsignedInFirstRoundSchedule.getSchedule().size() - 1) {
                                        Trip followTrip = unsignedInFirstRoundSchedule.getSchedule().get(t + 2);
                                        int idFollow = followTrip.getIdOfTrip();
                                        varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned2][idFollow].setUB(1);
                                        tripsAssignedVehicle.add(instance.getTrip(idFollow));
                                        System.out.println("fixed variable " + varVehicleArc[nbSchedulesAssignedToAVehicle][idTrip_unassigned2][idFollow]);
                                    }

                                }

                            }

                        }

                    }
                    //**************************
                }
//                }
                if (whetherAssigned) {
                    nbSchedulesAssignedToAVehicle++;
                    driverSchedulesAssigned.add(unsignedInFirstRoundSchedule);
                }

            }

        }
        //after set all the short connection, then check in the second round
        System.out.println("now is finished the first round assigned vehicle_" + nbSchedulesAssignedToAVehicle);
        System.out.println("all driver schedule assigned are " + driverSchedulesAssigned);
        System.out.println("nb driver schedule have short connection " + nbDriverShortConnectionSchedule);

        boolean whetherAssigned_secondRoundSchedule=false;

        // then next rond focus on all driving scheduling, and we want set the short connection arc which has 12 time difference
        for(int d=0; d<this.schedules.getSchedules().size();d++) {
            DriverSchedule driverSchedule_Second=this.schedules.getSchedules().get(d);
            // as we want they into other vehicles
            //if the whole schedule is driving and dont have any trip need 2
            // and never show up in the other schedules (for carry other driver as a passenger)
            // then we assign a vehicle
            if(!driverSchedulesAssigned.contains(driverSchedule_Second)) {
                boolean whetherAllDriving = true;
                boolean whetherAllJustNeed1 = true;
                boolean whetherAllNeverPresentInOtherSchedule = true;
                for (int tr = 0; tr < driverSchedule_Second.getSchedule().size(); tr++) {
                    Trip trip = driverSchedule_Second.getSchedule().get(tr);
                    boolean whetherDrivingTr = driverSchedule_Second.getSchedule().get(tr).getWhetherDriving();
                    if (!whetherDrivingTr) {
                        whetherAllDriving = false;
                        break;
                    }
                    if (trip.getNbVehicleNeed() != 1) {
                        whetherAllJustNeed1 = false;
                        break;
                    }
                    for (int od = 0; od < this.schedules.getSchedules().size(); od++) {
                        if (od != d) {
                            DriverSchedule driverSchedule = this.schedules.getSchedules().get(od);
                            boolean whetherTripPresent = driverSchedule.whetherTripPresent(trip.getIdOfTrip());
                            if (whetherTripPresent) {
                                whetherAllNeverPresentInOtherSchedule = false;
                                break;
                            }
                        }
                    }
                }

                if (whetherAllDriving && whetherAllJustNeed1 && whetherAllNeverPresentInOtherSchedule) {
                    for (int tr = 0; tr < driverSchedule_Second.getSchedule().size() - 1; tr++) {
                        Trip trip1 = driverSchedule_Second.getSchedule().get(tr);
                        Trip trip2 = driverSchedule_Second.getSchedule().get(tr + 1);
                        if (instance.getConnectionTime(trip1.getIdOfTrip(), trip2.getIdOfTrip()) <= instance.getShortConnectionTimeForDriver()) {
                            int departureOfShort=trip1.getDepartureTime();
//                            System.out.println("current short depature"+ );
                            int arrivalOfShort=trip2.getArrivalTime();
                            boolean whetherAssureNeedAnotherVehicle=true;
                            boolean whetherConflictAllTrip=false;
                            for(int a=0; a<tripsAssignedVehicle.size();a++) {
                                boolean whetherConflict_currentAssignedTrip=false;
                                for(int tripIndex=0;tripIndex<instance.getNbTrips();tripIndex++) {
                                    Trip tripInstance=instance.getTrip(tripIndex);
                                   if(tripsAssignedVehicle.contains(tripInstance)){
                                       int departureTime_extend= (int) (tripInstance.getDepartureTime()-0.5*instance.getMaxPlanTime());
                                       int arrivalTime_extend=(int)(tripInstance.getArrivalTime()+0.5*instance.getMaxPlanTime());

                                       if((departureOfShort>=departureTime_extend&&departureOfShort<=arrivalTime_extend)
                                               ||
                                               (arrivalOfShort>=departureTime_extend&&arrivalOfShort<=arrivalTime_extend)
                                       ){
                                           whetherConflict_currentAssignedTrip=true;
                                           System.out.println("departure_extended "+departureTime_extend);
                                           System.out.println("arrival_extended "+ arrivalTime_extend);
                                           System.out.println("check short departure " +(departureOfShort>=departureTime_extend&&departureOfShort<=arrivalTime_extend));
                                           System.out.println("check short arrival "+(arrivalOfShort>=departureTime_extend&&arrivalOfShort<=arrivalTime_extend) );
                                       }
                                   }
                                }
                                if(whetherConflict_currentAssignedTrip==false){
                                    break;
                                }
                            }
                            System.out.println("whether have no any conflict " +whetherConflictAllTrip);
                            if(whetherConflictAllTrip==true) {
                                whetherAssigned_secondRoundSchedule= true;
                                varVehicleUse[nbSchedulesAssignedToAVehicle].setLB(1);
                                varVehicleUse[nbSchedulesAssignedToAVehicle].setUB(1);
                                varVehicleArc[nbSchedulesAssignedToAVehicle][trip1.getIdOfTrip()][trip2.getIdOfTrip()].setLB(1);
                                varVehicleArc[nbSchedulesAssignedToAVehicle][trip1.getIdOfTrip()][trip2.getIdOfTrip()].setUB(1);
                                tripsAssignedVehicle.add(instance.getTrip(trip1.getIdOfTrip()));
                                tripsAssignedVehicle.add(instance.getTrip(trip2.getIdOfTrip()));
                                System.out.println("fixed variable " + varVehicleArc[nbSchedulesAssignedToAVehicle][trip1.getIdOfTrip()][trip2.getIdOfTrip()]);
                                break;
                            }
                        }
                    }
                    if (whetherAssigned_secondRoundSchedule) {
                        nbSchedulesAssignedToAVehicle++;
                        driverSchedulesAssigned.add(driverSchedule_Second);
                    }

                }


            }


        }
        System.out.println("Final driver schedule assigned : "+driverSchedulesAssigned);

    }


    public void extraCnstFixedWorkingStatusVariable() throws IloException {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            int idDriver = driverSchedule.getIdOfDriver();
            //System.out.println("in schedule" +d +" nbPassenger in Trip is equal to nb combine with passenger" +nbPassengerInCombineTrip);
            for (int i = 0; i < driverSchedule.getSchedule().size(); i++) {
                Trip currentTrip = driverSchedule.getSchedule().get(i);
                int currentIdTrip = currentTrip.getIdOfTrip();
                for (int o = 0; o < this.schedules.getSchedules().size(); o++) {
                    if (o != d) {
                        DriverSchedule driverSchedule_other = this.schedules.getSchedules().get(o);
                        boolean whetherCurrentTripInOtherSchedules = driverSchedule_other.whetherTripPresent(currentIdTrip);
                        if (whetherCurrentTripInOtherSchedules == false) {
                            boolean whetherCurrentDriving = driverSchedule.getSchedule().get(i).getWhetherDriving();
                            if (whetherCurrentDriving) {
                                varDriving[idDriver][currentIdTrip].setLB(1);
                                varDriving[idDriver][currentIdTrip].setUB(1);
                            }
                        }

                    }
                }
            }
        }
    }


    // add vehicle use order
    private void cnstForVehicleUseOrder() throws IloException {
        for (int v = 0; v < nbVehicle - 1; v++) {
            IloLinearNumExpr experVehicleUse = cplex.linearNumExpr();
            experVehicleUse.addTerm(varVehicleUse[v + 1], 1);
            experVehicleUse.addTerm(varVehicleUse[v], -1);
            IloConstraint constraint = cplex.addLe(experVehicleUse, 0, "vehicleOrder" + v);

        }

    }


    //this constraint is in model constraint (31)
    private void cnstChangeOverDuringDriverShortConnectionTime() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j) && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        //if () {
                        //System.out.println("short connection in driver schedule " + "trip_" + i + " and trip_" + j);
                        cplex.addEq(varDriverArc[d][i][j], 1);
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        for (int v = 0; v < nbVehicle; v++) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                        IloRange constraint = cplex.addLe(expr, 0, "shortConnectionDriver");
                        //}
                    }
                }
            }
        }
    }

    //this constraint is about the vehicle change from combined trip to a normal trip, which is (30)
    //either driver drives the leading vehicle in combined trip enter a normal trip; or changeover happen
    private void cnstVehicleChangeFromCombinedToNormalTrip() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() == 1) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&&(driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriving[d][i], 1);
                                    expr.addTerm(varLeading[v][i], 1);
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 2);
                                }
                            }
                        }
                    }
                }
            }
        }

    }



    private void cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            for (int i = 0; i < nbTrip; i++) {
                if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                    int nbVehicleInTripI = instance.getTrip(i).getNbVehicleNeed();
                    int min = nbVehicleInTripI;
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                            int nbVehicleInTripJ = instance.getTrip(j).getNbVehicleNeed();
                            if (nbVehicleInTripJ < min) {
                                min = nbVehicleInTripJ;
                            }
                            if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForVehicle()) {
                                IloLinearNumExpr expr = cplex.linearNumExpr();
                                expr.addTerm(varVehicleArc[v][i][j], min - 1);
                                for (int u = 0; u < nbVehicle; u++) {
                                    if (u != v) {
                                        expr.addTerm(varVehicleArc[u][i][j], -1);
                                    }
                                }
                                IloRange constraint = cplex.addLe(expr, 0, "chCo&CoST" + v);
                            }
                        }
                    }
                }
            }
        }
    }

    // this constraint  is about changing vehicles between two combined trips, which is constraint (28)
    // when previous combined lead by v, the latter combined not lead by v, changeover of driver happens
    private void cnstChangeVehicleFromCombinedToCombinedTrips() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {

                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&&(driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], 1);
                                    expr.addTerm(varDriving[d][j], 1);
                                    expr.addTerm(varLeading[v][i], 1);
                                    expr.addTerm(varLeading[v][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 3, "chCo&Co" + d);
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    //add NewConstraints 0619
    private void cnstChangeVehicleFromCombinedToCombinedTripsCorrespoindingVerLeadingOrder() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&&(driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], 1);
                                    expr.addTerm(varDriving[d][j], 1);
                                    expr.addTerm(varLeading[v][j], 1);
                                    expr.addTerm(varLeading[v][i], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 3, "chCo&Co" + d);
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    //add NewConstraint 0618
    public void cnstChangeOverDuringCombineToCombineWhenNotSuccessiveToVehicle()throws IloException{
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >=1.99) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varDriving[d][i], 1);
                                    expr.addTerm(varLeading[v][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j],-1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 2, "chNo&CoNotSuccessiveToVehicle" + d);
                                }
                            }
                        }
                    }
                }
            }
        }

    }

    // this constraint  is about changing vehicles between normal trip (one vehicle) to combined trip (several vehicles),
    // either driver drive the leading in v, or changeover occurs  which in paper is (27)
    private void cnstChangeVehicleFromNormalToCombinedTrips() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 1) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], 1);
                                    expr.addTerm(varDriving[d][j], 1);
                                    expr.addTerm(varLeading[v][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 2, "chNo&Co" + d);
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    // this constraint is about changing vehicles between normal trip   which is (26)
    // it describes if drive leave or separates with his original vehicle cause to changeover
    //change Constraints 0618 in the paper count only same status cases
    private void cnstChangeVehicleBetweenNormalTrips() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&&(driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                        cplex.addEq(varDriverArc[d][i][j], 1);
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        expr.addTerm(varDriving[d][i],1);
//                        expr.addTerm(varDriving[d][j],1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        for (int v = 0; v < nbVehicle; v++) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                        IloRange constraint = cplex.addLe(expr, 1, "chNo&No" + d);

                    }
                }
            }
        }
    }


    // this changeOver constraint is about the work status second constraint, which is (25) in paper
    private void cnstWorkStatusSecond() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        cplex.addEq(varDriverArc[d][i][j], 1);
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        expr.addTerm(varDriving[d][j], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varDriving[d][i], -1);
                        IloRange constraint = cplex.addLe(expr, 1, "statusChangeover_S" + d);
                    }
                }
            }
        }
    }

    //start here, we consider the changeover
    // this constraint is about the work status, which is (24) in paper
    private void cnstWorkStatusFirst() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        cplex.addEq(varDriverArc[d][i][j], 1);//force the driver arc ==1
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        expr.addTerm(varDriving[d][i], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varDriving[d][j], -1);
                        IloRange constraint = cplex.addLe(expr, 1, "staCh_F" + d);
                    }
                }
            }
        }

    }

//    // this constraint is the mix about the driving variable and driver arc, which is (21) in paper
    private void cnstDrivingAndArc() throws IloException {
        for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                IloLinearNumExpr expr = cplex.linearNumExpr();
                expr.addTerm(varDriving[d][i], 1);

                if (instance.whetherDriverCanEndAtTrip(d, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot() && driverSchedule.whetherTripPresent(i)) {
                            expr.addTerm(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()], -1);
                        }
                    }

                }

                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime() && driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        cplex.addEq(varDriverArc[d][i][j], 1);//force the driver arc ==1;// here I add this sentence 05.16
                        expr.addTerm(varDriverArc[d][i][j], -1);
                    }
                }
                IloRange constraint = cplex.addLe(expr, 0, "relationship D" + d + "Trip" + i);
            }
        }
    }

    // this constraint is about the max working time, which is (20) in  paper
    private void cnstWorkingTime() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            Driver driver = instance.getDriver(d);
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int i = 0; i < nbTrip; i++) {
                if (instance.whetherDriverCanEndAtTrip(d, i)) {
                    double arrivalTime = instance.getTrip(i).getArrivalTime();
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            expr.addTerm(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()], arrivalTime);
                        }
                    }
                }
            }

            for (int i = 0; i < nbTrip; i++) {
                if (instance.whetherDriverCanStartWithTrip(d, i)) {
                    Trip trip = instance.getTrip(i);
                    double departureTime = trip.getDepartureTime();
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            expr.addTerm(varDriverArc[d][depot.getIndexOfDepotAsStartingPoint()][i], -departureTime);
                        }
                    }
                }
            }
            IloRange constraint = cplex.addLe(expr, instance.getMaxWorkingTime(), "D" + d + "maxWorkTime");
        }
    }

    // this constraint is about the driving time, which is (19) in the paper
    private void cnstDrivingTime() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
//            int idDriver =driverSchedule.getIdOfDriver();
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int i = 0; i < nbTrip; i++) {
                Trip trip = instance.getTrip(i);
//                if (driverSchedule.whetherTripPresent(i)) {
                    double departureTime = trip.getDepartureTime();
                    double arrivalTime = trip.getArrivalTime();
                    expr.addTerm(varDriving[d][i], (arrivalTime - departureTime));

//                }

            }
            IloRange constraint = cplex.addLe(expr, instance.getMaxDrivingTime(), "D" + d + "drivingTime");
        }
    }

    // this constraint is about only one person drives the vehicle, which is (18) in the paper
    private void cnstOnlyOnePersonBeDrivingStatus() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            Trip trip = instance.getTrip(i);
            //if (trip.getNbVehicleNeed() == 2) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
                //System.out.println("combined Trip "+trip.getIdOfTrip());
                if(this.schedules.getSchedules().get(d).whetherTripPresent(trip.getIdOfTrip())) {
                    expr.addTerm(varDriving[d][i], 1);
                }
            }
            IloRange constraint = cplex.addEq(expr, 1, "dri_" + i);
            //}
        }
    }

    // this constraint is about at least one person in each trip, which is (17) in the paper
    private void cnstPassenger() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int d = 0; d < nbDriver; d++) {
                Driver driver = instance.getDriver(d);
                if (instance.whetherDriverCanEndAtTrip(d, i)) {
                    // end at trip i
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            expr.addTerm(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()], 1);
                        }
                    }
                }

                for (int j = 0; j < nbTrip; j++) {
                    //third case: traverse by trip i
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) <= instance.getMaxPlanTime()) {
                            expr.addTerm(varDriverArc[d][i][j], 1);
                        }
                    }
                }
            }
            IloRange constraint = cplex.addGe(expr, 1, "Pass" + "Trip" + i);
        }
    }

    private void cnstDriverFlowConstraintForTrip() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            Driver driver = instance.getDriver(d);
            for (int i = 0; i < nbTrip; i++) {
                IloLinearNumExpr exprFlowEnter = cplex.linearNumExpr();
                IloLinearNumExpr exprFlowOut = cplex.linearNumExpr();
                //first case: Start with trip i
                if (instance.whetherDriverCanStartWithTrip(d, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowEnter.addTerm(varDriverArc[d][depot.getIndexOfDepotAsStartingPoint()][i], 1);
                        }
                    }
                }
                //second case: End at trip i
                if (instance.whetherDriverCanEndAtTrip(d, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowOut.addTerm(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()], 1);
                        }
                    }
                }
                //third case: traverse by trip i
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(j, i) <= instance.getMaxPlanTime()) {
                            exprFlowEnter.addTerm(varDriverArc[d][j][i], 1);
                        }
                    }
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) <= instance.getMaxPlanTime()) {
                            exprFlowOut.addTerm(varDriverArc[d][i][j], 1);
                        }
                    }

                }
                IloConstraint constraint = cplex.addEq(exprFlowOut, exprFlowEnter, "dr" + d + "Trip" + i + "Flow");
            }
        }
    }

    // this is the constraint (9) for whether v leads in combined trip i limited by whether there is a v perform trip i
    private void cnstRelationshipOfVehicleLeadingAndTripArc() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            if (instance.getTrip(i).getNbVehicleNeed() > 1) {

                for (int v = 0; v < nbVehicle; v++) {
                    IloLinearNumExpr expr = cplex.linearNumExpr();
                    expr.addTerm(varLeading[v][i], 1);

                    //special case
                    if (instance.whetherVehicleCanEndAtTrip( i)) {
                        for (int k = 0; k < nbDepot; k++) {
                            Depot depot = instance.getDepot(k);
                            int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                            if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                                expr.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], -1);
                            }
                        }

                    }
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                    }
                    IloRange constraint = cplex.addLe(expr, 0, "LeadingTrip" + i + "V" + v);
                }
            }
        }
    }


    // this is the constraint (8) for those combined trips, in each only one leading vehicle
    private void cnstOneLeadingVehicleInCombTrip() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            if (instance.getTrip(i).getNbVehicleNeed() > 1) {
                IloLinearNumExpr expr = cplex.linearNumExpr();
                for (int v = 0; v < nbVehicle; v++) {
                    Vehicle vehicle = instance.getVehicle(v);
                    expr.addTerm(varLeading[v][i], 1);
                }
                IloRange constraint = cplex.addEq(expr, 1, "CombTrip" + i + "leadV");
            }
        }

    }


    // this constraint is for combine number of vehicle in each trip, which is (7) in paper
    private void cnstNbVehicleInTrip() throws IloException {
        // count the number of vehicles go out from trip i,
        // in each trip the total number of vehicle arcs equals required number of vehicles
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                Vehicle vehicle = instance.getVehicle(v);
                //first case: some vehicle can leave i enter the depot
                // then the vehicle go out to depot, then we need to know where is i end to obtain the out arc
                if (instance.whetherVehicleCanEndAtTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            expr.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], 1);
                        }
                    }

                }
                // second case some vehicle leave i to another trip j behind
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        expr.addTerm(varVehicleArc[v][i][j], 1);//------here we need assign the number of vehicles in each trip
                    }
                }
            }
            IloRange constraint = cplex.addEq(expr, instance.getTrip(i).getNbVehicleNeed(), "Trip" + i + "nbV");
        }
    }


    // this FlowConstraint about the trip, which is constraint (6) in paper
    private void cnstVehicleFlowConstraintForTrip() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            Vehicle vehicle = instance.getVehicle(v);
            for (int i = 0; i < nbTrip; i++) {
                IloLinearNumExpr exprFlowEnter = cplex.linearNumExpr();
                IloLinearNumExpr exprFlowOut = cplex.linearNumExpr();
                //Starting with trip i
                if (instance.whetherVehicleCanStartWithTrip( i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowEnter.addTerm(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i], 1);
                        }
                    }
                }
                //Ending with trip i
                if (instance.whetherVehicleCanEndAtTrip( i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowOut.addTerm(varVehicleArc[v][i][depot.getIndexOfDepotAsEndingPoint()], 1);
                        }
                    }
                }
                //general case
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(j, i) <= instance.getMaxPlanTime())
                            exprFlowEnter.addTerm(varVehicleArc[v][j][i], 1);
                    }

                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) <= instance.getMaxPlanTime())
                            exprFlowOut.addTerm(varVehicleArc[v][i][j], 1);
                    }

                }
                IloConstraint constraint = cplex.addEq(exprFlowOut, exprFlowEnter, "V" + v + "Trip" + i + "Flow");
            }
        }
    }


    /**
     * new  part about the vehicle and driver use and depot flow constraint
     */
    //__________________________________________________________________________________________________________________

    //constraint (2) for vehicle use and vehicle source and depot arc
    private void cnstRelationshipOfVehicleUseAndSourceDepot() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            IloLinearNumExpr exprVehicleUse = cplex.linearNumExpr();
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            exprVehicleUse.addTerm(varVehicleUse[v], 1);
            for (int k = 0; k < nbDepot; k++) {
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleUse, exprVehicleSourceDepot, "V" + v + "Use&SoDp");
        }
    }

    //constraint (3) for the vehicle source depot and depot sink arc
    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc() throws IloException {
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = instance.getDepot(k);
            int indexOfDepotInModel = depot.getIndexOfDepotAsStartingPoint();
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
                exprVehicleDepotSink.addTerm(varVehicleDepotSinkArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotSink, "Vehicle Dp" + k + "So&Si");

        }
    }

    //constraint (4) flow constraint for the depot and the source
    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
                IloLinearNumExpr exprVehicleDepotTrip = cplex.linearNumExpr();

                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);

                Depot depot = instance.getDepot(k);
                int indexOfDepotAsStartingPoint = depot.getIndexOfDepotAsStartingPoint();
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    Trip trip = instance.getTrip(j);
                    if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprVehicleDepotTrip.addTerm(varVehicleArc[v][indexOfDepotAsStartingPoint][j], 1);
                    }
                }

                IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotTrip, "V" + v + "Dp" + k + "SoFlow");

            }

        }

    }

    //constraint (5) flow constraint for the depot and sink
    private void cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
                IloLinearNumExpr exprVehicleTripDepot = cplex.linearNumExpr();

                exprVehicleDepotSink.addTerm(varVehicleDepotSinkArc[v][k], 1);

                Depot depot = instance.getDepot(k);
                int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                for (int i = 0; i < instance.getNbTrips(); i++) {
                    Trip trip = instance.getTrip(i);
                    if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprVehicleTripDepot.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], 1);
                    }
                }
                IloConstraint constraint = cplex.addEq(exprVehicleDepotSink, exprVehicleTripDepot, "V" + v + "Dp" + k + "SiFlow");
            }

        }

    }
    //_______________________________________________________________add constraint of driver part

    //constraint (12) for driver use and driver source and depot arc
    private void cnstRelationshipOfDriverUseAndSourceDepot() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            IloLinearNumExpr exprDriverUse = cplex.linearNumExpr();
            IloLinearNumExpr exprDriverSourceDepot = cplex.linearNumExpr();
            exprDriverUse.addTerm(varDriverUse[d], 1);
            for (int k = 0; k < nbDepot; k++) {
                exprDriverSourceDepot.addTerm(varDriverSourceDepotArc[d][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprDriverUse, exprDriverSourceDepot, "D" + d + "Use&SoDp");
        }
    }

    //constraint (13) for the driver source depot and depot sink arc
    private void cnstRelationshipOfDriverSourceDepotArcAndDriverDepotSinkArc() throws IloException {
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = instance.getDepot(k);
            for (int d = 0; d < instance.getMaxNbDriverAvailable(); d++) {
                IloLinearNumExpr exprDriverSourceDepot = cplex.linearNumExpr();
                IloLinearNumExpr exprDriverDepotSink = cplex.linearNumExpr();
                exprDriverSourceDepot.addTerm(varDriverSourceDepotArc[d][k], 1);
                exprDriverDepotSink.addTerm(varDriverDepotSinkArc[d][k], 1);
                IloConstraint constraint = cplex.addEq(exprDriverSourceDepot, exprDriverDepotSink, "Dp" + k + "So&Si");
            }
        }
    }

    //constraint (14) flow constraint for the depot and the source(source depot  and depot trip arc)
    private void cnstRelationshipOfDriverSourceDepotArcAndDriverDepotTripArc() throws IloException {
        for (int d = 0; d < instance.getMaxNbDriverAvailable(); d++) {
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprDriverSourceDepot = cplex.linearNumExpr();
                IloLinearNumExpr exprDriverDepotTrip = cplex.linearNumExpr();

                exprDriverSourceDepot.addTerm(varDriverSourceDepotArc[d][k], 1);

                Depot depot = instance.getDepot(k);
                int indexOfDepotAsStartingPoint = depot.getIndexOfDepotAsStartingPoint();
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    Trip trip = instance.getTrip(j);
                    if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprDriverDepotTrip.addTerm(varDriverArc[d][indexOfDepotAsStartingPoint][j], 1);
                    }
                }

                IloConstraint constraint = cplex.addEq(exprDriverSourceDepot, exprDriverDepotTrip, "D" + d + "Dp" + k + "SoFlow");

            }

        }

    }

    //constraint (15) flow constraint for the depot and sink
    private void cnstRelationshipOfDriverDepotSinkAndDepotTrip() throws IloException {
        for (int d = 0; d < instance.getMaxNbDriverAvailable(); d++) {
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprDriverDepotSink = cplex.linearNumExpr();
                IloLinearNumExpr exprDriverTripDepot = cplex.linearNumExpr();

                exprDriverDepotSink.addTerm(varDriverDepotSinkArc[d][k], 1);

                Depot depot = instance.getDepot(k);
                int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                for (int i = 0; i < instance.getNbTrips(); i++) {
                    Trip trip = instance.getTrip(i);
                    if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprDriverTripDepot.addTerm(varDriverArc[d][i][indexOfDepotAsEndingPoint], 1);
                    }
                }

                IloConstraint constraint = cplex.addEq(exprDriverDepotSink, exprDriverTripDepot, "D" + d + "Dp" + k + "SiFlow");

            }

        }

    }




    //____________________________________
    private void defineObjectiveFunction() throws IloException {
        //3. 定义目标函数 cost for the aircraft part in the objective function
        IloLinearNumExpr obj = cplex.linearNumExpr();
        // add new variable in the objective function
        //cost for using vehicle

        for (int v = 0; v < nbVehicle; v++) {
            obj.addTerm(varVehicleUse[v], instance.getFixedCostForVehicle());
        }
        //cost for vehicle idle time cost
        for (int v = 0; v < nbVehicle; v++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) //Attention: this shouldn't be omitted, otherwise it will cause the error, due to the infinite coefficients
                            obj.addTerm(varVehicleArc[v][i][j], instance.getIdleTimeCostForVehicle(i, j));
                    }
                }
            }
        }

        if (this.whetherConsiderChangeOverInModel) {
            //Case1: objective  considering everything including the changeover cost
//            cost of the changeover part here is what i need to modify
            for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
                for (int i = 0; i < nbTrip; i++) {
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            if (this.schedules.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                if (instance.getCostForChangeOver(i, j) < Integer.MAX_VALUE) {
                                    obj.addTerm(varChangeOver[d][i][j], instance.getCostForChangeOver(i, j));
                                }
                            }
                        }
                    }

                }
            }
        }
        //Case2: objective no consider the changeover
        IloObjective objective11 = cplex.addMinimize(obj);

    }


    // This part is the Decision Variables
    double fixedValue = 1.0;

    private void defineDecisionVariables() throws IloException {
        //1.初始化所有决定变量

        //CASE1: initialize all the variable size including the changeover variable
        //1.the dimension of the aircraft variables

        varVehicleArc = new IloNumVar[nbVehicle][nbNodes][nbNodes];
        // add new variable about using vehicle and driver or not
        varVehicleUse = new IloNumVar[nbVehicle];
        varDriverUse = new IloNumVar[nbDriver];
        varVehicleSourceDepotArc = new IloNumVar[nbVehicle][nbDepot];
        varVehicleDepotSinkArc = new IloNumVar[nbVehicle][nbDepot];
        //________________________________________________________________________________________this is for source and sink for the vehicle
        varDriverSourceDepotArc = new IloNumVar[nbDriver][nbDepot];
        varDriverDepotSinkArc = new IloNumVar[nbDriver][nbDepot];
//        //_________________________________________________________________________________________this is for source and sink for the driver
        //1.For the crew we also use arc form; and we add the variable to describe whether the driver is driving; whether the vehicle is leading;
        //whether the driver change his original place
        varDriverArc = new IloNumVar[nbDriver][nbNodes][nbNodes];
        varDriving = new IloNumVar[nbDriver][nbTrip];


        if (this.whetherConsiderChangeOverInModel == true) {
            varChangeOver = new IloNumVar[nbDriver][nbTrip][nbTrip];
            varLeading = new IloNumVar[nbVehicle][nbTrip];
        }

        //2.变量的类型及取值范围声明
        //variable of vehicle use -type and range
        // variable of vehicle pass which arc ---type and range
        if (this.whetherSolveRelaxationProblem == true) {
            // initialize the  common part of variables type and ranges when solve relaxation and changeover are considered
            for (int v = 0; v < nbVehicle; v++) {
                varVehicleUse[v] = cplex.numVar(0, 1, "x_v_" + v);
            }

            //variable of driver use --type and range
            for (int d = 0; d < nbDriver; d++) {
                varDriverUse[d] = cplex.numVar(0, 1, "x_d_" + d);
            }


            for (int v = 0; v < nbVehicle; v++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varVehicleSourceDepotArc[v][p] = cplex.numVar(0, 1, "x_v" + v + "_source_" + p);
                }
            }

            for (int v = 0; v < nbVehicle; v++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varVehicleDepotSinkArc[v][k] = cplex.numVar(0, 1, "x_v" + v + "_" + k + "_sink");
                }
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varDriverSourceDepotArc[d][p] = cplex.numVar(0, 1, "x_d" + d + "_source_" + p);
                }
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varDriverDepotSinkArc[d][k] = cplex.numVar(0, 1, "x_d" + d + "_" + k + "_sink");
                }
            }
            //___________________________________________________________________________________here is all the new variable
            for (int i = 0; i < nbNodes; i++) {
                for (int j = 0; j < nbNodes; j++) {
                    if (i < this.nbTrip && j < this.nbTrip) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            for (int v = 0; v < nbVehicle; v++) {
                                varVehicleArc[v][i][j] = cplex.numVar(0, 1, "x_v" + v + "_" + i + "_" + j);
                            }
                        }
                    } else {
                        for (int v = 0; v < nbVehicle; v++) {
                            varVehicleArc[v][i][j] = cplex.numVar(0, 1, "x_v" + v + "_" + i + "_" + j);
                        }
                    }
                }
            }

            // variables for driver pass which arcs---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        varDriverArc[d][i][j] = cplex.numVar(0, 1, "x_d" + d + "_" + i + "_" + j);
                    }
                }
            }

            // variable for whether diver is driving the arc---- type and range
            for (int d = 0; d < schedules.getSchedules().size(); d++) {
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
                for (int i = 0; i < nbTrip; i++) {
                    varDriving[d][i] = cplex.numVar(0, 1, "o_d" + d + "_" + i);
                }
            }


            if (this.whetherConsiderChangeOverInModel == true) {
                //case1: solve linear relaxation problem and considering all the variables including changeover variable
                // the type of variable whether changeover happen to the driver
                for (int d = 0; d < this.schedules.getSchedules().size(); d++) {// d range change from nbDriver to the size of driver schedules
                    for (int i = 0; i < nbTrip; i++) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (this.schedules.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                    varChangeOver[d][i][j] = cplex.numVar(0, 1, "y_d" + d + "_" + i + "_" + j);
                                }
                            }
                        }
                    }
                }

                // variable the type of variable whether leading the vehicle
                for (int v = 0; v < nbVehicle; v++) {
                    for (int i = 0; i < nbTrip; i++) {
                        varLeading[v][i] = cplex.numVar(0, 1, "l_v" + v + "_" + i);
                    }
                }
            } else {
                //case4: solve integer problem but not consider the change over variable so need to fix the working status now
                for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
                    DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
                    int idDriver = driverSchedule.getIdOfDriver();
                    for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                        Trip trip = driverSchedule.getSchedule().get(t);
                        int idTrip = trip.getIdOfTrip();
                        boolean whetherDrive = driverSchedule.getSchedule().get(t).getWhetherDriving();
                        if (whetherDrive) {
                            varDriving[idDriver][idTrip].setLB(1);
                            varDriving[idDriver][idTrip].setUB(1);
                        } else {
                            varDriving[idDriver][idTrip].setLB(0);
                            varDriving[idDriver][idTrip].setUB(0);
                        }

                    }
                }
            }
        } else {
            //the following code is to solve the mip
            // initialize the common variables type and range when solve binary integer problem including the changeover variables
            for (int v = 0; v < nbVehicle; v++) {
                varVehicleUse[v] = cplex.boolVar("x_v_" + v);
            }
            //variable of driver use --type and range
            for (int d = 0; d < nbDriver; d++) {
                //System.out.println("define nbDriverUse"+nbDriver);
                varDriverUse[d] = cplex.boolVar("x_d_" + d);
            }
            //fixed the value of DriverUse
            for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
                int idDriver = schedules.getSchedules().get(s).getIdOfDriver();
                varDriverUse[idDriver].setLB(fixedValue);
                varDriverUse[idDriver].setUB(fixedValue);
            }
            // for those not in driver schedules, i set the variable is fixed as 0
            for (int s = this.schedules.getSchedules().size(); s < nbDriver; s++) {
                varDriverUse[s].setLB(0);
                varDriverUse[s].setUB(0);
            }

            //add the new variable for the depot flow
            for (int v = 0; v < nbVehicle; v++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varVehicleSourceDepotArc[v][p] = cplex.boolVar("x_v" + v + "_source_" + p);
                }
            }
            for (int v = 0; v < nbVehicle; v++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varVehicleDepotSinkArc[v][k] = cplex.boolVar("x_v" + v + "_" + k + "_sink");
                }
            }

            for (int i = 0; i < nbNodes; i++) {
                for (int j = 0; j < nbNodes; j++) {
                    if (i < this.nbTrip && j < this.nbTrip) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            for (int v = 0; v < nbVehicle; v++) {
                                varVehicleArc[v][i][j] = cplex.boolVar("x_v" + v + "_" + i + "_" + j);
                                //System.out.println("check define variable " + "x_v" + v + "_" + i + "_" + j);
                            }
                        }
                    } else {
                        for (int v = 0; v < nbVehicle; v++) {
                            varVehicleArc[v][i][j] = cplex.boolVar("x_v" + v + "_" + i + "_" + j);
                        }
                    }
                }
            }
            for (int d = 0; d < nbDriver; d++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varDriverSourceDepotArc[d][p] = cplex.numVar(0, 1, "x_d" + d + "_source_" + p);
                }
            }
            //fixed the value of DriverSourceDepotArc
            for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
                int idDriver = driverSchedule.getIdOfDriver();
                int idDepot = driverSchedule.getIdOfDepot();
                varDriverSourceDepotArc[idDriver][idDepot].setLB(fixedValue);
                varDriverSourceDepotArc[idDriver][idDepot].setUB(fixedValue);
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varDriverDepotSinkArc[d][k] = cplex.numVar(0, 1, "x_d" + d + "_" + k + "_sink");
                }
            }
            //fixed the value of DriverDepotSinkArc
            for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
                int idDepot = driverSchedule.getIdOfDepot();
                int idDriver = driverSchedule.getIdOfDriver();
                varDriverDepotSinkArc[idDriver][idDepot].setLB(fixedValue);
                varDriverDepotSinkArc[idDriver][idDepot].setUB(fixedValue);
            }

            // variables for driver pass which arcs---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        varDriverArc[d][i][j] = cplex.boolVar("x_d" + d + "_" + i + "_" + j);
                    }
                }
            }
            //fix the varDriverArc
            for (int s = 0; s < schedules.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
                int idOfDriver = driverSchedule.getIdOfDriver();
                int indexDepotAsStartingPoint = driverSchedule.getIndexDepotAsStartingPoint();
                int firstTripId = (int) driverSchedule.getSchedule().get(0).getIdOfTrip();
                int lastTripId = (int) driverSchedule.getSchedule().get(driverSchedule.getSchedule().size() - 1).getIdOfTrip();
                int indexDepotAsEndingPoint = driverSchedule.getIndexDepotAsEndingPoint();
                varDriverArc[idOfDriver][indexDepotAsStartingPoint][firstTripId].setLB(fixedValue);
                varDriverArc[idOfDriver][indexDepotAsStartingPoint][firstTripId].setUB(fixedValue);
                varDriverArc[idOfDriver][lastTripId][indexDepotAsEndingPoint].setLB(fixedValue);
                varDriverArc[idOfDriver][lastTripId][indexDepotAsEndingPoint].setUB(fixedValue);
                for (int i = 0; i < nbTrip; i++) {
                    for (int j = 0; j < nbTrip; j++) {
                        if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                            varDriverArc[idOfDriver][i][j].setLB(fixedValue);
                            varDriverArc[idOfDriver][i][j].setUB(fixedValue);
                        }
                    }
                }
            }

            // variable for whether diver is driving the arc---- type and rang
            //in the second phase this variable is totally be re-decided again,not fixed,
            // not only for the combined trip  but also the non-combined trip
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    varDriving[d][i] = cplex.boolVar("o_d" + d + "_" + i);
                }
            }

            if (this.whetherConsiderChangeOverInModel) {
                //Case3: initialize the all variables type and range when solve binary integer problem including the changeover variables
                // the type of variable whether changeover happen to the driver
                for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
                    for (int i = 0; i < nbTrip; i++) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (this.schedules.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                    varChangeOver[d][i][j] = cplex.boolVar("y_d" + d + "_" + i + "_" + j);
                                }
                            }
                        }
                    }
                }

                // variable the type of variable whether leading the vehicle
                for (int v = 0; v < nbVehicle; v++) {
                    for (int i = 0; i < nbTrip; i++) {
                        varLeading[v][i] = cplex.boolVar("l_v" + v + "_" + i);
                    }
                }
            } else {
                //case4: solve integer problem but not consider the change over variable so need to fix the working status now
                for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
                    DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
                    int idDriver = driverSchedule.getIdOfDriver();
                    for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                        Trip trip = driverSchedule.getSchedule().get(t);
                        int idTrip = trip.getIdOfTrip();
                        boolean whetherDrive = driverSchedule.getSchedule().get(t).getWhetherDriving();
                        if (whetherDrive) {
                            varDriving[idDriver][idTrip].setLB(fixedValue);
                            varDriving[idDriver][idTrip].setUB(fixedValue);
                        } else {
                            varDriving[idDriver][idTrip].setLB(0);
                            varDriving[idDriver][idTrip].setUB(0);
                        }

                    }
                }

            }
        }
    }

    // here is get solution from solver then put into the solution
    private Solution getSolutionFromCplex() throws IloException {
        Solution solution = new Solution(instance, schedules);
        //give vehicle path from the cplex solution
        for (int v = 0; v < nbVehicle; v++) {
            if (cplex.getValue(varVehicleUse[v]) > 0.99) {//here I change 0 to 0.99
                //System.out.println("Check 1 whether vehicle use "+v+" "+ cplex.getValue(varVehicleUse[v]));
                PathForVehicle pathForVehicle = new PathForVehicle(instance, v);
                Vehicle vehicle = this.instance.getVehicle(v);
                int firstTrip = -1;
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (cplex.getValue(varVehicleSourceDepotArc[v][k]) > 0.99) {
                        //System.out.println("Check 2:  varVehicle "+v+" "+ " source depot_" +k );
                        for (int i = 0; i < nbTrip; i++) {
                            if (instance.whetherVehicleCanStartWithTrip( i)) {
                                if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                                    if (cplex.getValue(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.99) {
                                        // System.out.println("Check 3:  varVehicle "+v+" "+ "start Trip_" +i );
                                        firstTrip = i;
                                        pathForVehicle.addTripInVehiclePath(instance.getTrip(firstTrip));
                                    }
                                }
                            }
                        }
                    }
                }
                // find the other trips for that vehicle
                int currentTrip = firstTrip;

                boolean findNextTrip = true;
                while (findNextTrip) {
                    findNextTrip = false;
                    for (int l = 0; l < this.nbTrip; l++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(currentTrip, l) <= instance.getMaxPlanTime()) {
                            if (instance.getIdleTimeCostForVehicle(currentTrip, l) < Integer.MAX_VALUE) {
                                if (cplex.getValue(varVehicleArc[v][currentTrip][l]) > 0.99) {
                                    pathForVehicle.addTripInVehiclePath(instance.getTrip(l));
                                    currentTrip = l;
                                    findNextTrip = true;
                                }
                            }
                        }

                    }
                }
                System.out.println(pathForVehicle);
                solution.addPathInSetForVehicle(pathForVehicle);

            }
        }

        //give crew path from cplex solution
        //0529 only have variable  driving the solution of driver would change
        if (this.whetherConsiderChangeOverInModel) {
            for (int d = 0; d < schedules.getSchedules().size(); d++) {
                PathForDriver pathForDriver = new PathForDriver(instance, d);
                Driver driver = this.instance.getDriver(d);
                DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
                for (int i = 0; i < driverSchedule.getSchedule().size(); i++) {
                    int idOfTrip = driverSchedule.getSchedule().get(i).getIdOfTrip();
                    if (instance.getTrip(idOfTrip).getNbVehicleNeed() == 1) {
                        boolean whetherDriverOperate = false;
                        if (cplex.getValue(varDriving[d][idOfTrip]) > 0.9999) {
                            whetherDriverOperate = true;
                        }

                        int idOfVehicleInTrip = Integer.MAX_VALUE;

                        for (int v = 0; v < solution.getPathForVehicles().size(); v++) {
                            if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfTrip))) {
                                idOfVehicleInTrip = v;
                            }
                        }

                        TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idOfTrip), idOfVehicleInTrip, whetherDriverOperate);
                        pathForDriver.addTripInDriverPath(tripWithDriveInfos);
                    } else {
                        // here is for the combined trip we want driver driving the leading vehicle
                        // pay attention: passenger is not also in leading vehicle, but we dont calculate the cost from passenger to passenger
                        if (cplex.getValue(varDriving[d][idOfTrip]) > 0.9999) {
                            int idOfVehicleInTrip = Integer.MAX_VALUE;
                            for (int v = 0; v < solution.getPathForVehicles().size(); v++) {

                                if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfTrip))
                                        && cplex.getValue(varLeading[v][idOfTrip]) > 0.9999
                                ) {
                                    idOfVehicleInTrip = v;
                                }
                            }
                            TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idOfTrip), idOfVehicleInTrip, true);
                            pathForDriver.addTripInDriverPath(tripWithDriveInfos);
                        } else {// now driver is a passenger, we always put the passenger in the leading vehicle.!!!!! this is wrong!!!!!!!!!!!!!
                            int idOfVehicleInTrip = Integer.MAX_VALUE;
                            for (int v = 0; v < solution.getPathForVehicles().size(); v++) {


                                if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfTrip))
                                        //********************how to print which vehicle for the case-passenger in combine trip, be careful from passenger to passenger
//                                        && solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfFormerTrip))
//                                        && (cplex.getValue(varChangeOver[d][idOfFormerTrip][idOfTrip])<0.0001)//which only means before he is also a passenger,
//                                        // not information about vehicle, but by analyzing, it should stay in the same as before, or we can see it will stay as leading vehicle
//                                        && (instance.getTrip(idOfFormerTrip).getNbVehicleNeed()==1)
                                        //*******************now i just put the passenger always in the leading vehicle*********
                                        && (cplex.getValue(varLeading[v][idOfTrip]) > 0.9999)) {
                                    //passenger will stay at the vehicle like it stays before ,
                                    // (which implys the trip before should also be single not a combine) this should not be always correct
                                    //or to simply I just print the solution in the leading one, it will not infulence?
                                    idOfVehicleInTrip = v;
                                }

                            }
                            TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idOfTrip), idOfVehicleInTrip, false);
                            pathForDriver.addTripInDriverPath(tripWithDriveInfos);

                        }

                    }

                }
                System.out.println(pathForDriver);
                solution.addPathInSetForDriver(pathForDriver);
            }

        }

        return solution;
    }

    public double getTimeInSec() {
        return timeInMilliSec / 1000;
    }


    public double getLowerBound() {
        return lowerBound;
    }

    public double getUpperBound() {
        return upperBound;
    }

    public double getGap() {
        double decimalNumber = 100 * (upperBound - lowerBound) / upperBound;
        return decimalNumber;
    }


    @Override
    public String toString() {
        return "SolverBasedOnDriverSchedule{" + '}';
    }


    public static void main(String[] args) throws IloException, IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.15.txt");
//        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.25.txt");
//        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips100_combPer0.08.txt");
//        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips200_combPer0.08.txt");
//        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day2_nbTrips200_combPer0.15.txt");
        //InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips250_combPer0.25.txt");
        //InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips450_combPer0.25.txt");
        // InstanceReader reader = new InstanceReader("inst_nbCity10_Size240_Day1_nbTrips200_combPer0.15.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);



        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.15.txt", instance);
        //SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.25.txt", instance);
        //SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips100_combPer0.08.txt", instance);
//        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips200_combPer0.08.txt", instance);
  //      SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day2_nbTrips200_combPer0.15.txt", instance);
        //SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips250_combPer0.25.txt", instance);
        //SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day3_nbTrips450_combPer0.25.txt", instance);
        //SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity10_Size240_Day1_nbTrips200_combPer0.15.txt", instance);


        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);

        String warmStartFileName = "warmSPhase_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.15.txt";
//        String warmStartFileName = "warmSPhase_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.25.txt";
//        String warmStartFileName = "warmSPhase_inst_nbCity05_Size180_Day1_nbTrips100_combPer0.08.txt";

//       String warmStartFileName = "warmSPhase_inst_nbCity05_Size180_Day1_nbTrips200_combPer0.08.txt";
//               String warmStartFileName = "warmSPhase_inst_nbCity05_Size180_Day2_nbTrips200_combPer0.15.txt";
       SolverBasedOnDriverSchedule solverBasedOnDriverSchedule = new SolverBasedOnDriverSchedule(instance, schedules, warmStartFileName, false,true);

//        boolean whetherConsiderChangeOver = true;
//SolverBasedOnDriverSchedule solverBasedOnDriverSchedule = new SolverBasedOnDriverSchedule(instance, schedules, false);
       //SolverBasedOnDriverSchedule solverBasedOnDriverSchedule = new SolverBasedOnDriverSchedule(instance, schedules, false, true);

        // print solution
        Solution sol = solverBasedOnDriverSchedule.solveWithCplex();
//        if (sol != null) {
//            sol.printInfile("sol.txt");
//            if (whetherConsiderChangeOver) {
//                System.out.println("total changeover cost: " + sol.getTotalChangeoverCostForAllDriver());
//                System.out.println("nb changeovers: " + sol.getNbChangeOvers());
//                System.out.println("nbChangeover per driver because of changing driving status: " + sol.getNbChangeOverPerDriver_Status());
//                System.out.println("nb changeovers per driver because of changing vehicle " + sol.getNbChangeOverPerDriver_Vehicle());
//            }
//        }
        System.out.println(sol);
        System.out.println("totalCost: " +sol.getTotalCost());
        System.out.println("totalFixedCost: " +sol.getTotalFixedCost());

        System.out.println("totalIdleTimeCost: "+sol.getTotalIdleTimeCost());
        System.out.println("totalIdleCostForDriver"+sol.getIdleTimeCostOfAllDriversInPlanning());
        System.out.println("totalIdleCostForVehicle"+sol.getIdleTimeCostOfAllVehiclesInPlanning());

        System.out.println("totalChangeoverCost:" + sol.getTotalChangeoverCostForAllDriver());
        System.out.println("time : " + solverBasedOnDriverSchedule.getTimeInSec() + " s");
        System.out.println("lb : " + solverBasedOnDriverSchedule.getLowerBound());
        System.out.println("ub : " + solverBasedOnDriverSchedule.getUpperBound());
    }

}
