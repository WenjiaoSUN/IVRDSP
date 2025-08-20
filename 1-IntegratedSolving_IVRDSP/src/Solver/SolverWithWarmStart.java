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
import Solution.PathForDriver;
import Solution.Solution;
import Solution.TripWithDriveInfos;

import java.io.*;

import java.text.DecimalFormat;
import java.util.ArrayList;

public class SolverWithWarmStart {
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

    public SolverWithWarmStart(Instance instance) throws IloException {
        this.instance = instance;
        this.nbVehicle = instance.getMaxNbVehicleAvailable();
        this.nbDriver = instance.getMaxNbDriverAvailable();
        this.nbTrip = instance.getNbTrips();
        this.nbDepot = instance.getNbDepots();
        this.nbNodes = nbTrip + 2 * nbDepot;  //this is to avoid the path become a circle
        this.warmStartFilePath = null;
        this.whetherSolveRelaxationProblem = false;
    }

    public SolverWithWarmStart(Instance instance, String warmStartFilePath, Boolean whetherSolveRelaxationProblem) throws IloException {
        this(instance);
        this.warmStartFilePath = warmStartFilePath;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
    }


    public Solution solveWithCplex() {
        try {
            cplex = new IloCplex();
            //cplex.setParam(IloCplex.Param.MIP.Strategy.File, 2);//give a warm start value from an outside file
            defineDecisionVariables();//____________________this we update
            defineObjectiveFunction();

            //------------------------------------below this is new
            cnstRelationshipOfVehicleUseAndSourceDepot(); //（2）
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc(); //（3）****
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc(); //（4）
            cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc(); //（5）*****
            //--------------------------------------up this is new
            cnstVehicleFlowConstraintForTrip();//(6) Vehicle flow constraint for trip
            cnstnbVehicleInTrip(); //constraint (7)
            cnstOneLeadingVehicleInCombTrip();//constraint (8)
            cnstRelationshipOfVehicleLeadingAndTripArc();//constraint (9)
            //------------------------------------below this is new
            cnstRelationshipOfDriverUseAndSourceDepot(); //（12）
            cnstRelationshipOfDriverSourceDepotArcAndDriverDepotSinkArc(); //（13）
            cnstRelationshipOfDriverSourceDepotArcAndDriverDepotTripArc(); //（14）****
            cnstRelationshipOfDriverDepotSinkAndDepotTrip(); //（15）****
            //--------------------------------------up this is new
            //****************************************************************** below we add new constraints 2023.11.24
            cnstUseVehicleOrder();
            cnstUseDriverOrder();
            cnstDriverOnlyOneShortConOut();
            cnstDriverOnlyOneShortConIn();
            //****************************************************************** above we add new constraints 2023.11.24
            cnstDriverFlowConstraintForTrip();//(16)
            cnstPassenger();//(17)
            cnstDriving();//(18)
            cnstDrivingTime();//(19)
            cnstWorkingTime();//(20)//==========change a little bit
            cnstDrivingAndArc();//(21)
            cnstWorkStatusFirst();//(24)
            cnstWorkStatusSecond();//(25)
            cnstChangeVehicleBetweenNormalTrips();//(26)//change 0619
            cnstChangeVehicleFromNormalToCombinedTrips();//(27)

            cnstChangeVehicleFromCombinedToCombinedTrips();//(28)
            cnstChangeOverDuringCombineToCombineWhenNotSuccessiveToVehicle();//Add0619
            cnstChangeVehicleFromCombinedToCombinedTripsCorrespoindingVerLeadingOrder();//Add0619
            cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime();//(29)
            cnstVehicleChangeFromCombinedToNormalTrip();//(30)

            cnstChangeOverDuringDriverShortConnectionTime();//(31)

            // 5. export the model
            cplex.exportModel("modelOfRoutingAndScheduling.lp");

            cplex.setParam(IloCplex.Param.TimeLimit, 7200);// limit the time is two hour
            cplex.setParam(IloCplex.Param.Threads, 1);
            //here parameter for gap is only for the small instance which gap is 0.01 but in a very short time
             cplex.setParam(IloCplex.Param.MIP.Tolerances.MIPGap,1e-04);
           // cplex.setParam(IloCplex.Param.MIP.Limits.Nodes, 0);// 这里我为了得到初始的solution特地加上的MIP define 就停止

            //cplex.setParam(IloCplex.Param.Parallel, 1);
            //cplex.setParam(IloCplex.Param.MIP.Strategy.PresolveNode,0);//Node presolve strategy.
            // Set the HeurFreq parameter to -1 to turn off the node heuristic
            // cplex.setParam(IloCplex.Param.MIP.Strategy.HeuristicFreq, -1);
            // cplex.setParam(IloCplex.Param.MIP.Strategy.VariableSelect, 4);//try a less expensive variable selection strategy pseudo reduced costs.
            // cplex.setParam(IloCplex.Param.Emphasis.MIP, 1);//this emphasize feasibility over optimality
            // ----------------------------------------------here is for the warm start
            // Create a warm start according to a solution file
            if (this.warmStartFilePath != null && this.whetherSolveRelaxationProblem == false) {
                addWarmStartBeforeSolve(warmStartFilePath);
            }
            // ----------------------------------------------here is after the warm start

            // 6. solve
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
                System.out.println("lp problem not be solved");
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

        cplex.close();
        cplex.end();

        return null;

    }


    private void addWarmStartBeforeSolve(String warmStartFilePath) throws IOException, IloException {
        if (warmStartFilePath != null) {
            File warmStartFile = new File(warmStartFilePath);
            ArrayList<IloNumVar> startVar = new ArrayList<>();
            ArrayList<Integer> starValue = new ArrayList<>();

            try {
                FileReader fileReader = new FileReader(warmStartFile);
                BufferedReader bufferedReader = new BufferedReader(fileReader);

                String line = bufferedReader.readLine();//read first line
                int index = 0;

                while (line.startsWith("//") || line.startsWith("The") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }
//
////              //Here is the part for varChangeOver[idOfDriver][idOfFirstTrip][idOfSecondTrip]
                while (line != null && line.startsWith("passengerAndNonLeading")) {
                    String[] values;
                    values = line.split(" ");
                    int m = 1;
                    startVar.add(index, varDriving[Integer.valueOf(values[m])][Integer.valueOf(values[m + 1])]);
                    starValue.add(index, 0);
//                  p
                    index++;
                    startVar.add(index, varLeading[Integer.valueOf(values[m])][Integer.valueOf(values[m + 1])]);
                    starValue.add(index, 0);
//                    System.out.println("varLeading(NonLeading)" + varLeading[Integer.valueOf(values[m])][Integer.valueOf(values[m + 1])]);
                    index++;
                    line = bufferedReader.readLine();

                }

                while (line.startsWith("//") || line.startsWith("The") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }
                //below here is vehicle arc part including vehicle use,vehicle source and sink depot, vehicle arc starting from depot ending to*****
                int idOfVehicle = 0;
                for (int v = 0; v < instance.getMaxNbVehicleAvailable(); v++) {
                    String[] values;
                    values = line.split(" ");
                    //varVehicleUse
                    startVar.add(index, varVehicleUse[idOfVehicle]);
                    starValue.add(index, 1);
                    //System.out.println("varVehicleUse " + varVehicleUse[idOfVehicle]);
                    index++;
                    //varVehicleSourceDepot&varVehicleDepotSink
                    startVar.add(index, varVehicleSourceDepotArc[idOfVehicle][Integer.valueOf(values[2])]);
                    starValue.add(index, 1);
                    //System.out.println("varVehicleSourceDepot: " + varVehicleSourceDepotArc[idOfVehicle][Integer.valueOf(values[3])]);
                    index++;
                    startVar.add(index, varVehicleDepotSinkArc[idOfVehicle][Integer.valueOf(values[2])]);
                    starValue.add(index, 1);
                    //System.out.println("varVehicleDepotSink: " + varVehicleDepotSinkArc[idOfVehicle][Integer.valueOf(values[3])]);
                    index++;
                    //varVehicleArc (including the depot to trip and trip to depot)
                    int i = 3;
                    while (i < values.length - 1) {
//                            System.out.println("idOfCurrentVehicle" + idOfVehicle);
//                            System.out.println("index" + index);
//                         System.out.println("Warm start file: varVehicleArc: " + varVehicleArc[idOfVehicle][Integer.valueOf(values[i])][Integer.valueOf(values[i + 1])]);
                        startVar.add(index, varVehicleArc[idOfVehicle][Integer.valueOf(values[i])][Integer.valueOf(values[i + 1])]);
                        starValue.add(index, 1);
                        i++;
                        index++;
                    }
                    line = bufferedReader.readLine();
                    idOfVehicle = idOfVehicle + 1;
                }

                while (line.startsWith("//") || line.startsWith("The") || line.isEmpty()) {
                    line = bufferedReader.readLine();
                }
                int idOfDriver = 0;

                for (int d = 0; d < instance.getMaxNbDriverAvailable(); d++) {
                    String[] values;
                    values = line.split(" ");
                    //varDriverUse
                    startVar.add(index, varDriverUse[idOfDriver]);
                    starValue.add(index, 1);
                    index++;
                    startVar.add(index, varDriverSourceDepotArc[idOfDriver][Integer.valueOf(values[2])]);
                    starValue.add(index, 1);
                    //System.out.println("Warm start file: varDriverSourceDepot: " + varDriverSourceDepotArc[idOfDriver][Integer.valueOf(values[3])]);
                    index++;
                    startVar.add(index, varDriverDepotSinkArc[idOfDriver][Integer.valueOf(values[2])]);
                    starValue.add(index, 1);
                    //System.out.println("varDriverDepotSink: " + varDriverDepotSinkArc[idOfDriver][Integer.valueOf(values[3])]);
                    index++;
                    //varDriverDriverArc (including the depot to trip and trip to depot)
                    int j = 3;
                    while (j < values.length - 1) {
//                            System.out.println("idOfCurrentDriver" + idOfDriver);
//                            System.out.println("index" + index);
                        //System.out.println("varDriverArc:" + varDriverArc[idOfDriver][Integer.valueOf(values[j])][Integer.valueOf(values[j + 1])]);
                        startVar.add(index, varDriverArc[idOfDriver][Integer.valueOf(values[j])][Integer.valueOf(values[j + 1])]);
                        starValue.add(index, 1);
                        j++;
                        index++;
                    }
                    line = bufferedReader.readLine();
                    idOfDriver = idOfDriver + 1;
                }

//                // *********This is for the driving part, but maybe it not necessary, as we already give the trip arc to the driver*****************
////                    //Here is the part for varDriving[idOfDriver][idOfTrip]
//                while (line.startsWith("//") || line.startsWith("The") || line.isEmpty()) {
//                    line = bufferedReader.readLine();
//                }
//                idOfDriver = 0;
//                for (int d = 0; d < instance.getMaxNbDriverAvailable(); d++) {
//                    String[] values;
//                    values = line.split(" ");
//                    //varDriving[idOfDriver][idOfTrip]
//                    int l = 2;
//                    while (l < values.length) {
//                        startVar.add(index, varDriving[idOfDriver][Integer.valueOf(values[l])]);
//                        starValue.add(index, 1.0);
//                        //System.out.println("varDriving: " + varDriving[idOfDriver][Integer.valueOf(values[l])]);
//                        index++;
//                        l++;
//                    }
//                    line = bufferedReader.readLine();
//                    idOfDriver = idOfDriver + 1;
//                }

                fileReader.close();
                bufferedReader.close();
                IloNumVar[] vars = new IloNumVar[startVar.size()];
                double[] vals = new double[starValue.size()];
                for (int i = 0; i < startVar.size(); i++) {
                    vars[i] = startVar.get(i);
                }
                for (int i = 0; i < starValue.size(); i++) {
                    vals[i] = starValue.get(i);
                }
                cplex.addMIPStart(vars, vals);
            } catch (IOException e) {
                System.out.println("exception during warm start to read the file");
                System.out.println(e.getMessage());
            } catch (NumberFormatException e) {
                System.out.println("exception during warm start to read the file");
                System.out.println(e.getMessage());
            } catch (IloException e) {
                System.out.println("exception during warm start to read the file");
                System.out.println(e.getMessage());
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

        for (int d = 0; d < nbDriver; d++) {
            if (cplex.getValue(varDriverUse[d]) > 0.9999) {
                //System.out.println("driver" + d + " is used in the planing");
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
                    //System.out.println("vehicle" + v + "_" + depot.getIndexOfDepotAsEndingPoint() + "_sink=1.0");
                }
            }
            for (int i = 0; i < nbTrip; i++) {
                if (instance.whetherVehicleCanStartWithTrip(v, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.9999) {
                                // System.out.println("vehicle" + v + "_" + depot.getIndexOfDepotAsStartingPoint() + "_" + i + "=1.0");
                            }
                        }
                    }
                }

                if (instance.whetherVehicleCanEndAtTrip(v, i)) {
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
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        //check whether there is arc before let cplex get the value
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {//here pay attention: if the value is not less than infinitive, then we couldn't get the value of this variable, because it is not show up in the model
                            // System.out.println("trip_"+i+"trip_"+j);
                            if (cplex.getValue(varVehicleArc[v][i][j]) == 1) {
                                // System.out.println("vehicle" + v + "_" + i + "_" + j + "=" + cplex.getValue(varVehicleArc[v][i][j]));
                            }

                        }
                    }
                }
            }
//
        }
        // here is to print out the solution of the driver solution
        for (int d = 0; d < nbDriver; d++) {
            Driver driver = instance.getDriver(d);
            for (int i = 0; i < nbTrip; i++) {
                if (instance.whetherDriverCanStartWithTrip(d, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varDriverSourceDepotArc[d][k]) > 0.9999) {
                                // System.out.println("driver" + d + "_source_" + depot.getIndexOfDepotAsStartingPoint() + "=1.0");
                            }
                            if (cplex.getValue(varDriverArc[d][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.9999) {
                                //System.out.println("driver" + d + "_" + depot.getIndexOfDepotAsStartingPoint() + "_" + i + "=1.0");
                            }
                        }
                    }
                }

                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (instance.whetherDriverCanEndAtTrip(d, i)) {
                        for (int k1 = 0; k1 < nbDepot; k1++) {
                            Depot depot1 = instance.getDepot(k1);
                            if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                                if (cplex.getValue(varDriverDepotSinkArc[d][k]) > 0.9999) {
                                    // System.out.println("driver" + d + "_" + depot.getIndexOfDepotAsEndingPoint() + "_sink=1.0");
                                }
                                if (cplex.getValue(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()]) > 0.9999) {
                                    //System.out.println("driver" + d + "_"+i+ "_"+ depot.getIndexOfDepotAsEndingPoint()  + "=1.0");
                                }
                            }
                        }

                    }

                }

                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForDriver(i, j) < Integer.MAX_VALUE) {
                            if (cplex.getValue(varDriverArc[d][i][j]) > 0.9999) {
                                //System.out.println("driver" + d + "_" + i + "_" + j + "=" + cplex.getValue(varDriverArc[d][i][j]));
                            }

                            if (cplex.getValue(varChangeOver[d][i][j]) > 0.9999) {
                                System.out.println("ChangeOver happen between trip_" + i + " and trip_" + j + " for driver" + "_" + d);

                            }
                        }
                    }
                }
            }
        }

        // here is to print out which vehicle is leading during the combine part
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

        //Here is to print out which driver is driving the trip
        for (int i = 0; i < nbTrip; i++) {
            for (int d = 0; d < nbDriver; d++) {
                Driver driver = instance.getDriver(d);
                if (instance.whetherDriverCanEndAtTrip(d, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()]) == 1) {
                                if (cplex.getValue(varDriving[d][i]) > 0.9999) {
                                    //System.out.println("driver" + "_" + d + " drive" + " Trip" + "_" + i);
                                    if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                                        System.out.println("driver_" + d + "is driving in combined trip_" + i);
                                    }
                                }

                            }
                        }
                    }
                }
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForDriver(i, j) < Integer.MAX_VALUE) {
                            if (cplex.getValue(varDriverArc[d][i][j]) > 0.9999) {
                                if (cplex.getValue(varDriving[d][i]) > 0.9999) {
                                    // System.out.println("driver" + "_" + d + " drive" + " Trip" + "_" + i);
                                    if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                                        System.out.println("driver_" + d + " drive combined trip_" + i);
                                    }
                                }
                            }

                        }
                    }
                }
            }
        }


    }

    //************Below here is to add new constraints **********************2023.11.24
    //for short connection go out
    private void cnstUseVehicleOrder() throws IloException {
        for (int v = 0; v < nbVehicle - 1; v++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            expr.addTerm(varVehicleUse[v + 1], 1);
            expr.addTerm(varVehicleUse[v], -1);
            IloRange constraint = cplex.addLe(expr, 0);
        }
    }

    private void cnstUseDriverOrder() throws IloException {
        for (int d = 0; d < nbDriver - 1; d++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            expr.addTerm(varDriverUse[d + 1], 1);
            expr.addTerm(varDriverUse[d], -1);
            IloConstraint constraint = cplex.addLe(expr, 0);
        }
    }

    private void cnstDriverOnlyOneShortConOut() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                IloLinearNumExpr expr = cplex.linearNumExpr();
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                            && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        expr.addTerm(varDriverArc[d][i][j], 1);
                    }
                }
                IloConstraint constraint = cplex.addLe(expr, 1);
            }
        }

    }

    private void cnstDriverOnlyOneShortConIn() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int j = 0; j < nbTrip; j++) {
                IloLinearNumExpr expr = cplex.linearNumExpr();
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime()
                            && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        expr.addTerm(varDriverArc[d][j][i], 1);
                    }
                }
                IloConstraint constraint = cplex.addLe(expr, 1);
            }
        }
    }


    //***********Above here is to add new constraints************************2023.11..24


    private void cnstChangeOverDuringDriverShortConnectionTime() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                            && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        for (int v = 0; v < nbVehicle; v++) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                        IloRange constraint = cplex.addLe(expr, 0);
                    }
                }
            }
        }
    }

    //this constraint is about the vehicle change from combined trip to a normal trip, which is (30)
    //either driver drives the leading vehicle in combined trip enter a normal trip; or changeover happen
    private void cnstVehicleChangeFromCombinedToNormalTrip() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                    && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForVehicle()
                                    && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForDriver()) {
                                if (instance.getTrip(j).getNbVehicleNeed() == 1) {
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
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                    && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForVehicle()) {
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



    //add NewConstraints 0619
    private void cnstChangeVehicleFromCombinedToCombinedTripsCorrespoindingVerLeadingOrder() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                        && instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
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
        for (int d = 0; d < nbDriver; d++) {
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >=1.99) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                        && instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varDriving[d][i], 1);
                                    expr.addTerm(varLeading[v][j], 1);// it doesnt matter we change li to lj
                                    expr.addTerm(varVehicleArc[v][i][j], -1);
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

    // this constraint  is about changing vehicles between two combined trips, which is constraint (28)
    // when previous combined lead by v, the latter combined not lead by v, changeover of driver happens
    private void cnstChangeVehicleFromCombinedToCombinedTrips() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                        && instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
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

    // this constraint  is about changing vehicles between normal trip (one vehicle) to combined trip (several vehicles),
    // either driver drive the leading in v, or changeover occurs  which in paper is (27)
    private void cnstChangeVehicleFromNormalToCombinedTrips() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 1) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                        && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForVehicle()
                                        && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForDriver()) {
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



    // this constraint is about changing vehicles between normal trip   which is (26) //change 0619
    // it describes if drive leave or separates with his original vehicle cause to changeover
    private void cnstChangeVehicleBetweenNormalTrips() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                            IloLinearNumExpr expr = cplex.linearNumExpr();
                            expr.addTerm(varDriverArc[d][i][j], 1);
                            expr.addTerm(varDriving[d][i],1);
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
    }


    // this changeOver constraint is about the work status second constraint, which is (25) in paper
    private void cnstWorkStatusSecond() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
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
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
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

    // this constraint is the mix about the driving variable and driver arc, which is (21) in paper
    private void cnstDrivingAndArc() throws IloException {
        for (int d = 0; d < nbDriver; d++) {
            Driver driver = instance.getDriver(d);
            for (int i = 0; i < nbTrip; i++) {
                IloLinearNumExpr expr = cplex.linearNumExpr();
                expr.addTerm(varDriving[d][i], 1);
                if (instance.whetherDriverCanEndAtTrip(d, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            expr.addTerm(varDriverArc[d][i][depot.getIndexOfDepotAsEndingPoint()], -1);
                        }
                    }

                }
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime())
                        expr.addTerm(varDriverArc[d][i][j], -1);
                }
                IloRange constraint = cplex.addLe(expr, 0, "D" + d + "Trip" + i);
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
        for (int d = 0; d < nbDriver; d++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int i = 0; i < nbTrip; i++) {
                Trip trip = instance.getTrip(i);
                int departureTime = trip.getDepartureTime();
                int arrivalTime = trip.getArrivalTime();
                expr.addTerm(varDriving[d][i], (arrivalTime - departureTime));
            }
            IloRange constraint = cplex.addLe(expr, instance.getMaxDrivingTime(), "D" + d + "drivingTime");
        }
    }

    // this constraint is about only one person drives the vehicle, which is (18) in the paper
    private void cnstDriving() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int d = 0; d < nbDriver; d++) {
                expr.addTerm(varDriving[d][i], 1);
            }
            IloRange constraint = cplex.addEq(expr, 1, "dri_" + i);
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
                        expr.addTerm(varDriverArc[d][i][j], 1);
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
                    if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime())
                        exprFlowEnter.addTerm(varDriverArc[d][j][i], 1);

                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime())
                        exprFlowOut.addTerm(varDriverArc[d][i][j], 1);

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
                    if (instance.whetherVehicleCanEndAtTrip(v, i)) {
                        for (int k = 0; k < nbDepot; k++) {
                            Depot depot = instance.getDepot(k);
                            int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                            if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                                expr.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], -1);
                            }
                        }

                    }
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime())
                            expr.addTerm(varVehicleArc[v][i][j], -1);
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
    private void cnstnbVehicleInTrip() throws IloException {
        // count the number of vehicles go out from trip i,
        // in each trip the total number of vehicle arcs equals required number of vehicles
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                Vehicle vehicle = instance.getVehicle(v);
                //first case: some vehicle can leave i enter the depot
                // then the vehicle go out to depot, then we need to know where is i end to obtain the out arc
                if (instance.whetherVehicleCanEndAtTrip(v, i)) {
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
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime())
                        expr.addTerm(varVehicleArc[v][i][j], 1);//------here we need assign the number of vehicles in each trip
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
                if (instance.whetherVehicleCanStartWithTrip(v, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowEnter.addTerm(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i], 1);
                        }
                    }
                }
                //Ending with trip i
                if (instance.whetherVehicleCanEndAtTrip(v, i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowOut.addTerm(varVehicleArc[v][i][depot.getIndexOfDepotAsEndingPoint()], 1);
                        }
                    }
                }
                //general case
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime())
                        exprFlowEnter.addTerm(varVehicleArc[v][j][i], 1);

                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime())
                        exprFlowOut.addTerm(varVehicleArc[v][i][j], 1);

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
                Depot depot = instance.getDepot(k);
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
            for (int v = 0; v < instance.getMaxNbVehicleAvailable(); v++) {
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
                exprVehicleDepotSink.addTerm(varVehicleDepotSinkArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotSink, "Vehicle Dp" + k + "So&Si");

        }
    }

    //constraint (4) flow constraint for the depot and the source
    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc() throws IloException {
        for (int v = 0; v < instance.getMaxNbVehicleAvailable(); v++) {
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
        for (int v = 0; v < instance.getMaxNbVehicleAvailable(); v++) {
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
        int cpt = 0;
        /**
         * add new variable in the objective function
         * */

        //cost for using vehicle
        for (int v = 0; v < nbVehicle; v++) {
            cpt++;
            obj.addTerm(varVehicleUse[v], instance.getFixedCostForVehicle());
        }

        //cost for using driver
        for (int d = 0; d < nbDriver; d++) {
            cpt++;
            obj.addTerm(varDriverUse[d], instance.getFixedCostForDriver());
        }
        System.out.println("cpt = " + cpt);
        System.out.println("nb = " + (nbTrip * nbTrip * nbVehicle));

        for (int v = 0; v < nbVehicle; v++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {

                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {//Attention: this shouldn't be omitted, otherwise it will cause the error, due to the infinite coefficients
                            cpt++;
                            obj.addTerm(varVehicleArc[v][i][j], instance.getIdleTimeCostForVehicle(i, j));
                        }
                    }

                }
            }
        }
        System.out.println("cpt = " + cpt);
        // cost of crew in the object function;
        /**
         attention the cost ; we need to know the cost for the whole path
         */
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {

                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForDriver(i, j) < Integer.MAX_VALUE) { //Attention: this shouldn't be omitted, otherwise it will cause the error, due to the infinite coefficients
                            cpt++;
                            obj.addTerm(varDriverArc[d][i][j], instance.getIdleTimeCostForDriver(i, j));
                        }
                    }
                }
            }
        }
        System.out.println("cpt = " + cpt);
        //cost of the changeover part here is what i need to modify
        for (int d = 0; d < nbDriver; d++) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getCostForChangeOver(i, j) < Integer.MAX_VALUE
                                && instance.getIdleTimeCostForDriver(i, j) < Integer.MAX_VALUE) {
                            cpt++;
                            obj.addTerm(varChangeOver[d][i][j], instance.getCostForChangeOver(i, j));
                        }
                    }
                }

            }
        }
        System.out.println("cpt = " + cpt);
        IloObjective objective11 = cplex.addMinimize(obj);
    }


    // This part is the Decision Variables
    private void defineDecisionVariables() throws IloException {
        //初始化所有决定变量
        //1.the dimension of the aircraft variables
        varVehicleArc = new IloNumVar[nbVehicle][nbNodes][nbNodes];
        /**
         * add new variable about using vehicle and driver or not
         * */
        varVehicleUse = new IloNumVar[nbVehicle];
        varDriverUse = new IloNumVar[nbDriver];

        /**
         * add new variable about describing depot flow constraint
         */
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
        varLeading = new IloNumVar[nbVehicle][nbTrip];
        varChangeOver = new IloNumVar[nbDriver][nbTrip][nbTrip];

        //2.变量的类型及取值范围声明
        //variable of vehicle use -type and range
        // variable of vehicle pass which arc ---type and range
        /**
         * add two new variable range about use of vehicle and driver
         * */
        if (this.whetherSolveRelaxationProblem == true) {
            for (int v = 0; v < nbVehicle; v++) {
                varVehicleUse[v] = cplex.numVar(0, 1, "x_v_" + v);
            }

            //variable of driver use --type and range
            for (int d = 0; d < nbDriver; d++) {
                varDriverUse[d] = cplex.numVar(0, 1, "x_d_" + d);
            }
            /**
             * add the new variable for the depot flow
             */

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

            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        if (i < this.nbTrip && j < this.nbTrip) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                varVehicleArc[v][i][j] = cplex.numVar(0, 1, "x_v" + v + "_" + i + "_" + j);
                            }
                        } else {
                            varVehicleArc[v][i][j] = cplex.numVar(0, 1, "x_v" + v + "_" + i + "_" + j);
                        }
                    }
                }
            }

            // variables for driver pass which arcs---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        if (i < this.nbTrip && j < this.nbTrip) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                                    varDriverArc[d][i][j] = cplex.numVar(0, 1, "x_d" + d + "_" + i + "_" + j);
                                }
                            }
                        } else {
                            varDriverArc[d][i][j] = cplex.numVar(0, 1, "x_d" + d + "_" + i + "_" + j);

                        }

                    }
                }
            }

            // variable for whether diver is driving the arc---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    varDriving[d][i] = cplex.numVar(0, 1, "o_d" + d + "_" + i);
                }
            }

            // variable the type of variable whether leading the vehicle
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    varLeading[v][i] = cplex.numVar(0, 1, "l_v" + v + "_" + i);
                }
            }

            // the type of variable whether changeover happen to the driver
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            if (instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                                varChangeOver[d][i][j] = cplex.numVar(0, 1, "y_d" + d + "_" + i + "_" + j);
                            }
                        }
                    }
                }
            }
        } else { //not solve relaxation problem
            for (int v = 0; v < nbVehicle; v++) {
                varVehicleUse[v] = cplex.boolVar("x_v_" + v);

            }

            //variable of driver use --type and range
            for (int d = 0; d < nbDriver; d++) {
                varDriverUse[d] = cplex.boolVar("x_d_" + d);
            }
            /**
             * add the new variable for the depot flow
             */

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

            for (int d = 0; d < nbDriver; d++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varDriverSourceDepotArc[d][p] = cplex.boolVar("x_d" + d + "_source_" + p);
                }
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varDriverDepotSinkArc[d][k] = cplex.boolVar("x_d" + d + "_" + k + "_sink");
                }
            }

            //___________________________________________________________________________________here is all the new variable
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        if (i < this.nbTrip && j < this.nbTrip) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                                    varVehicleArc[v][i][j] = cplex.boolVar("x_v" + v + "_" + i + "_" + j);
                                }
                            }
                        } else {
                            varVehicleArc[v][i][j] = cplex.boolVar("x_v" + v + "_" + i + "_" + j);
                        }

                    }
                }
            }
            // variables for driver pass which arcs---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        if (i < this.nbTrip && j < this.nbTrip) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                                    varDriverArc[d][i][j] = cplex.boolVar("x_d" + d + "_" + i + "_" + j);
                                }
                            }
                        } else {
                            varDriverArc[d][i][j] = cplex.boolVar("x_d" + d + "_" + i + "_" + j);
                        }

                    }
                }
            }

            // variable for whether diver is driving the arc---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    varDriving[d][i] = cplex.boolVar("o_d" + d + "_" + i);
                }
            }

            // variable the type of variable whether leading the vehicle
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    varLeading[v][i] = cplex.boolVar("l_v" + v + "_" + i);
                }
            }

            // the type of variable whether changeover happen to the driver
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            if (instance.getConnectionTime(i, j) < Integer.MAX_VALUE) {
                                varChangeOver[d][i][j] = cplex.boolVar("y_d" + d + "_" + i + "_" + j);
                            }
                        }
                    }
                }
            }

        }


    }


    // here is get solution from solver then put into the solution
    // here I need to rethink about it, I need to rewrite how to obtain the solution from cplex
    private Solution getSolutionFromCplex() throws IloException {
        Solution solution = new Solution(instance);
        //give vehicle path from the cplex solution
        for (int v = 0; v < instance.getMaxNbVehicleAvailable(); v++) {
            if (cplex.getValue(varVehicleUse[v]) > 0.999) {
                PathForVehicle pathForVehicle = new PathForVehicle(instance, v);
                Vehicle vehicle = this.instance.getVehicle(v);
                int firstTrip = -1;
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (cplex.getValue(varVehicleSourceDepotArc[v][k]) > 0.99) {
                        for (int i = 0; i < nbTrip; i++) {
                            if (instance.whetherVehicleCanStartWithTrip(v, i)) {
                                if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                                    if (cplex.getValue(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.99) {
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
                //System.out.println("currentTrip" + currentTrip);

                boolean findNextTrip = true;
                while (findNextTrip) {
                    findNextTrip = false;
                    for (int l = 0; l < this.nbTrip; l++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(currentTrip, l) <= instance.getMaxPlanTime()) {
                            if (instance.getIdleTimeCostForVehicle(currentTrip, l) < Integer.MAX_VALUE) {
                                //System.out.println("check varVehicleArc" + cplex.getValue(varVehicleArc[v][currentTrip][l]));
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
        for (int d = 0; d < instance.getMaxNbDriverAvailable(); d++) {
            if (cplex.getValue(varDriverUse[d]) > 0.9999) {
                PathForDriver pathForDriver = new PathForDriver(instance, d);
                Driver driver = this.instance.getDriver(d);
                // find the first trip to the driver
                int firstTrip = -1;
                for (int i = 0; i < nbTrip; i++) {
                    boolean drivingStatus = false;
                    int idOfVehicleInTrip = Integer.MAX_VALUE;
                    if (instance.whetherDriverCanStartWithTrip(d, i)) {
                        for (int k = 0; k < nbDepot; k++) {
                            if (cplex.getValue(varDriverSourceDepotArc[d][k]) > 0.9999) {
                                Depot depot = instance.getDepot(k);
                                if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                                    if (cplex.getValue(varDriverArc[d][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.9999) {
                                        firstTrip = i;
                                        for (int v = 0; v < solution.getPathForVehicles().size(); v++) {
                                            PathForVehicle pathForVehicle = solution.getPathForVehicles().get(v);
                                            if (pathForVehicle.isPresentInPath(instance.getTrip(i))) {
                                                idOfVehicleInTrip = instance.getVehicle(v).getIdOfVehicle();

                                            }

                                        }
                                        if (cplex.getValue(varDriving[d][i]) > 0.9999) {
                                            drivingStatus = true;
                                        }
                                        TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(i), idOfVehicleInTrip, drivingStatus);
                                        pathForDriver.addTripInDriverPath(tripWithDriveInfos);
                                        //System.out.println("vehicle_"+v+"path whether contain combined Trip"+pathForVehicle.isPresentInPath(instance.getTrip(16)));

                                    }

                                }
                            }
                        }
                    }
                }
                //find the other trip for the driver
                int currentTrip = firstTrip;
                boolean findNextTrip = true;
                boolean drivingStatus = false;
                int idOfVehicleInTrip = Integer.MAX_VALUE;
                while (findNextTrip) {
                    findNextTrip = false;
                    for (int i = 0; i < nbTrip; i++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(currentTrip, i) <= instance.getMaxPlanTime()) {
                            if (instance.getIdleTimeCostForDriver(currentTrip, i) < Integer.MAX_VALUE) {
                                if (cplex.getValue(varDriverArc[d][currentTrip][i]) > 0.9999) {
                                    if (cplex.getValue(varDriving[d][i]) > 0.9999) {
                                        drivingStatus = true;
                                        for (int v = 0; v < solution.getPathForVehicles().size(); v++) {
                                            if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(i))) {
                                                if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                                                    if (cplex.getValue(varLeading[v][i]) > 0.5) {
                                                        System.out.println("when driver" + d + "is driving in combine trip, varLeading" + cplex.getValue(varLeading[v][i]));
                                                        idOfVehicleInTrip = v;
                                                    }
                                                } else {
                                                    idOfVehicleInTrip = v;
                                                }

                                            }
                                        }

                                    } else {//driver is working as passenger now
                                        for (int v = 0; v < solution.getPathForVehicles().size(); v++) {
                                            if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(i))) {
                                                if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                                                    if (cplex.getValue(varLeading[v][i]) > 0.5) {
                                                        System.out.println("when driver" + d + "is a passenger in combined trip, varLeading" + cplex.getValue(varLeading[v][i]));
                                                        idOfVehicleInTrip = v;

                                                    }
                                                } else {
                                                    idOfVehicleInTrip = v;
                                                }
                                            }
                                        }

                                    }
                                    TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(i), idOfVehicleInTrip, drivingStatus);
                                    pathForDriver.addTripInDriverPath(tripWithDriveInfos);
                                    currentTrip = i;
                                    findNextTrip = true;

                                }

                            }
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
        double decimalNumber =100* (upperBound - lowerBound) / upperBound;
        return decimalNumber;
    }


    @Override
    public String toString() {
        return "SolverWithWarmStart{" +
                //"instance=" + instance +
                '}';
    }


    public static void main(String[] args) throws IloException {
        // Set maximum heap size to 4 gigabytes
//        String[] command = {
//                "java",
//                "-Xmx8g", // Set maximum heap size to 4 gigabytes
//                "-javaagent:C:\\Program Files\\JetBrains\\IntelliJ IDEA Community Edition 2022.1.4\\lib\\idea_rt.jar=64690:C:\\Program Files\\JetBrains\\IntelliJ IDEA Community Edition 2022.1.4\\bin",
//                "-Dfile.encoding=UTF-8",
//                "-classpath",
//                "C:\\Users\\wsun\\IdeaProjects\\4(2)Vehicle routing and scheduling\\VehicleRoutingAndDriverScheduling - unknowNbVehicleAndDriverAndUnknowDepotVersion\\out\\production\\RoutingAndScheduling;C:\\Program Files\\IBM\\ILOG\\CPLEX_Studio2211\\cplex\\lib\\cplex.jar",
//                "Solver.SolverWithWarmStart"
//        };
        //to solve  Java heap space
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.08.txt");

        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);
        System.out.println("nbArcs: " + instance.getNbArcs());

        String warmStartFileName = "feaSol_nbCity05_Size180_Day1_nbTrips050_combPer0.08.txt";


        //String warmStartFilePath = "C:\\Users\\wsun\\IdeaProjects\\4(2)Vehicle routing and scheduling\\VehicleRoutingAndDriverScheduling - unknowNbVehicleAndDriverAndUnknowDepotVersion" +
        //"feaSol_nbCity05_Size180_Day2_nbTrips200_combPer0.1.txt";

        SolverWithWarmStart solverWithWarmStart = new SolverWithWarmStart(instance, warmStartFileName, false);

        // print solution
        Solution sol = solverWithWarmStart.solveWithCplex();
        if (sol != null) {
            sol.printInfile("sol.txt");
        }
        //System.out.println(sol);
        System.out.println("time : " + solverWithWarmStart.getTimeInSec() + " s");
        System.out.println("lb : " + solverWithWarmStart.getLowerBound());
        System.out.println("ub : " + solverWithWarmStart.getUpperBound());
    }

}
