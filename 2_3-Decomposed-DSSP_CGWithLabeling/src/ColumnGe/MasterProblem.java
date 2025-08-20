package ColumnGe;

import Generator.SubPSolByLabelingForAllDepots;
import Instance.Instance;
import Instance.InstanceReader;
import Solution.Solution;
import Solution.DriverSchedule;
import Solution.SchedulesReader;
import ilog.concert.*;
import ilog.cplex.IloCplex;

import java.io.IOException;
import java.util.ArrayList;
import Instance.TripWithWorkingStatus;

public class MasterProblem {
    private Instance instance;
    private ArrayList<DriverSchedule> driverSchedules;
    private IloCplex cplex;
    private ArrayList<IloNumVar> varNbTimeSelectSchedule;
    private IloNumVar[][] varShortConnectionIsPerformed;
    private IloObjective objective;
    private SubPSolByLabelingForAllDepots subPSolByLabelingForAllDepots;
    private IloRange[] rangeConstraintNbDriver;
    private IloRange[] rangeConstraintOneDriving;
    private IloRange[] rangeConstraintShortConnectionOut;
    private IloRange[] rangeConstraintShortConnectionIn;
    private IloRange[][] rangeConstraintLinkShortConnection;
    private IloRange rangeNbAvailableDriver;
    private IloRange[][] rangeWhetherSelectedShortConnection;
    private static final double EPS = 0.000001;
    private long remainingTime = 3600000;//limit for each iteration solving pricing problem
    private int iteration;
    private long startTime = System.currentTimeMillis();
    private long finalTimeCost = 0;
    private double initRMPVal_OnlyFeaSchInput = Double.MAX_VALUE;//this is only use for the group1, not very useful for the other group
    private double totalTimeOfSolSubPByCplex = 0;
    private double totalTimeOfSolSubPByLabeling = 0;
    private double totalTimeOfCplexSolveFinalIntegerProblem = 0;
    private double totalTimeOfSolRMPByCplex = 0;
    private double[] dualValOfConstNbDriver;//lambda
    private double[] dualValOfRMPConstOneDriverDrive;//beta
    private double[][] dualValOfConstLinkShortCon;//zeta
    private double dualValOfConstNbAvaDriver;//gamma
    // Get the number of variables
    int numVars;
    // Get the number of constraints
    int numConstraints;
    public MasterProblem(Instance instance, Solution solution) {
        this.instance = instance;//input
        this.driverSchedules = new ArrayList<>();//output

        initializeSchedule(solution);
        System.out.println("Initialize schedules");
        // Here is we according to initialize schedules solve sub-problem (without dual value)
        this.subPSolByLabelingForAllDepots =
                new SubPSolByLabelingForAllDepots(this.instance, this);
        this.dualValOfConstNbDriver = new double[instance.getNbTrips()];
        this.dualValOfRMPConstOneDriverDrive = new double[instance.getNbTrips()];
        this.dualValOfConstLinkShortCon = new double[instance.getNbTrips()][instance.getNbTrips()];
        this.dualValOfConstNbAvaDriver = Double.MAX_VALUE;
    }
    private void initializeSchedule(Solution solution) {
        for (int s = 0; s < solution.getDriverSchedules().size(); s++) {
            DriverSchedule driverSchedule = solution.getDriverSchedules().get(s);
            this.driverSchedules.add(driverSchedule);
        }

    }
    public void createModelRMP() throws IloException {
        this.cplex = new IloCplex();
        //1.1 define decision variables
        defineDecisionVariables();
        //1.2  dual variables
        dualVariables();
        //2. define Objective function
        defineObjectiveFunction();
        //3. addConstraints
        //ChangePartQi 1 (in total there are three part involved it)
//        cnstNbDriversInEachTrip();
        // remove short connection 0  (7) constraints
        cnstOneDrivingInEachTrip();
        cnstOneShortConnectionOut();//(39) for all type of task, not only combine, from normal to normal, as long as the passener seperate to another task
        cnstOneShortConnectionIn();//(40)  for all type of task, not only combine, from normal to normal, as long as one task has peseenger enter from 1 another task to the "driver task"3, driver may from 2 to 3
        cnstLinkShortConnectionAndSelectedSchedule();//(41)
        cnstEnoughNbDriversForSchedules();
        cnstUpperBoundOfWhetherShortConnectionIsPerformed();//(43)
    }
    private void cnstUpperBoundOfWhetherShortConnectionIsPerformed() throws IloException {
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    IloLinearNumExpr expr = this.cplex.linearNumExpr();
                    expr.addTerm(1, this.varShortConnectionIsPerformed[i][j]);
                    this.rangeWhetherSelectedShortConnection[i][j] = this.cplex.addLe(expr, 1);
                }
            }
        }
    }
    private void cnstEnoughNbDriversForSchedules() throws IloException {
        IloLinearNumExpr expr = this.cplex.linearNumExpr();
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            expr.addTerm(1, this.varNbTimeSelectSchedule.get(k));
        }
        this.rangeNbAvailableDriver = this.cplex.addLe(expr, instance.getNbDriverAvailable());
    }
    private void cnstLinkShortConnectionAndSelectedSchedule() throws IloException {
        //Constraint for the short connection linking constraints
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    IloLinearNumExpr expr = this.cplex.linearNumExpr();
                    for (int k = 0; k < this.driverSchedules.size(); k++) {
                        expr.addTerm(this.driverSchedules.get(k).getCoefficientForShortConnectionB(i, j), this.varNbTimeSelectSchedule.get(k));
                    }
                    expr.addTerm(-instance.getNbDriverAvailable(), this.varShortConnectionIsPerformed[i][j]);
                    this.rangeConstraintLinkShortConnection[i][j] = this.cplex.addLe(expr, 0, "link" + i + j);
                }
            }
        }
    }
    private void cnstOneShortConnectionIn() throws IloException {
        //Constraints for only one short connection go into i
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getShortConnectionTimeForDriver()) {
                    expr.addTerm(1, this.varShortConnectionIsPerformed[j][i]);
                }
            }
            this.rangeConstraintShortConnectionIn[i] = this.cplex.addLe(expr, 1, "ShortConnectionIn" + i);
        }
    }
    private void cnstOneShortConnectionOut() throws IloException {
        //Constraints for only one short connection going out from i
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    expr.addTerm(1, this.varShortConnectionIsPerformed[i][j]);
                }
            }
            this.rangeConstraintShortConnectionOut[i] = this.cplex.addLe(expr, 1, "ShortConnectionOut" + i);

        }
    }
    private void cnstOneDrivingInEachTrip() throws IloException {
        //Constraints for have only one driver driving in a trip
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int k = 0; k < this.driverSchedules.size(); k++) {
                if (this.driverSchedules.get(k).getCoefficientA(i) != 0) {
                    expr.addTerm(this.driverSchedules.get(k).getCoefficientG(i), this.varNbTimeSelectSchedule.get(k));
                }
            }
            this.rangeConstraintOneDriving[i] = this.cplex.addEq(expr, 1, "OneDrivingInTrip_" + i);
        }
    }

    private void cnstNbDriversInEachTrip() throws IloException {
        //Constraints for have enough number of drivers in each trip
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int k = 0; k < this.driverSchedules.size(); k++) {
                expr.addTerm(this.driverSchedules.get(k).getCoefficientA(i), this.varNbTimeSelectSchedule.get(k));
            }
            this.rangeConstraintNbDriver[i] = this.cplex.addGe(expr, this.instance.getTrip(i).getNbVehicleNeed(), "nbDriverInTrip_" + i); // here i am not sure it is q_i  (this.instance.getTrip(i).getNbVehicleNeed())
            // or just one

        }
    }
    private void defineObjectiveFunction() throws IloException {
        IloLinearNumExpr obj = this.cplex.linearNumExpr();
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            obj.addTerm(this.varNbTimeSelectSchedule.get(k), this.driverSchedules.get(k).getCostC());
        }
        this.objective = this.cplex.addMinimize(obj);
    }
    private void dualVariables() {
        //dual value
        this.rangeConstraintNbDriver = new IloRange[this.instance.getNbTrips()];//lameda
        this.rangeConstraintOneDriving = new IloRange[this.instance.getNbTrips()];//beta
        this.rangeConstraintShortConnectionOut = new IloRange[this.instance.getNbTrips()];//xi
        this.rangeConstraintShortConnectionIn = new IloRange[this.instance.getNbTrips()];//eta
        this.rangeConstraintLinkShortConnection = new IloRange[this.instance.getNbTrips()][this.instance.getNbTrips()];//zeta
        //gamma 1 dem
        this.rangeWhetherSelectedShortConnection = new IloRange[this.instance.getNbTrips()][this.instance.getNbTrips()];//alpha
    }
    private void defineDecisionVariables() throws IloException {
        //1 decision variables
        this.varNbTimeSelectSchedule = new ArrayList<>();
        this.varShortConnectionIsPerformed = new IloNumVar[instance.getNbTrips()][instance.getNbTrips()];

        for (int k = 0; k < this.driverSchedules.size(); k++) {
            IloNumVar varSelect = cplex.numVar(0, Double.MAX_VALUE, "theta");
            this.varNbTimeSelectSchedule.add(varSelect);
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    this.varShortConnectionIsPerformed[i][j] = cplex.numVar(0, Double.MAX_VALUE, "rho");
                }
            }
        }
    }
    public int[] solveRMPWithCplex() {
        // Here is the first time solve RMP with cplex
        try {
            //create the model
            createModelRMP();

            // Get the number of variables
            numVars = cplex.getNcols();
            // Get the number of constraints
            numConstraints = cplex.getNrows();
            System.out.println("Number of variables : " + numVars);
            System.out.println("Number of constraints: " + numConstraints);

            // export the model
            cplex.exportModel("RMP.lp");
            cplex.setParam(IloCplex.Param.TimeLimit, remainingTime / 1000); //here we limit the running time is 1 hour
            cplex.setParam(IloCplex.Param.Threads, 1);
            // solve
            cplex.setOut(System.out);


            cplex.solve();
            System.out.println("MasterProblem obj = " + this.cplex.getObjValue());
            //*******************************Here is to store the dual value in order to give the labeling algorithm use it as a parameter when calculate the reduced cost****************
            storeAllDualValuesForLabelingAlg();// here is to store the dual value first time after solve the initial columns

            this.dualValOfConstNbAvaDriver = cplex.getDual(this.rangeNbAvailableDriver);
            //*******************************Here is to store the dual value in order to give the labeling algorithm use it as a parameter when calculate the reduced cost****************
            printOutSolutionOfVariables();

        } catch (IloException e) {
            throw new RuntimeException(e);
        }
        return new int[0];
    }
    private void printOutSolutionOfVariables() throws IloException {
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            if (cplex.getValue(varNbTimeSelectSchedule.get(k)) > 0.99) { // Variable in master problem theta
//                    System.out.println("this schedule " + k + " is selected ");
//                    System.out.println("schedule:" + this.driverSchedules.get(k));
            }
        }
        // remove short connection 5 in Master problem print out variable
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {// Variable in master problem rho
                    if (cplex.getValue(varShortConnectionIsPerformed[i][j]) > 0.99) {
//                            System.out.println(" short connection between trip_" + i + " and trip_" + j+ "is performed, variable value" +cplex.getValue(varShortConnectionIsPerformed[i][j]));
                    }
                }
            }
        }
    }
    private void storeAllDualValuesForLabelingAlg() throws IloException {
//        // ChangePartQi 2
//        for (int i = 0; i < instance.getNbTrips(); i++) {
//            this.dualValOfConstNbDriver[i] = cplex.getDual(this.rangeConstraintNbDriver[i]);//lambda
//        }
        for (int i = 0; i < instance.getNbTrips(); i++) {
            this.dualValOfRMPConstOneDriverDrive[i] = cplex.getDual(this.rangeConstraintOneDriving[i]);//beta
        }
        // remove shortConnection Dual 1
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    this.dualValOfConstLinkShortCon[i][j] = cplex.getDual(this.rangeConstraintLinkShortConnection[i][j]);//zeta
                }
            }
        }
        this.dualValOfConstNbAvaDriver = cplex.getDual(this.rangeNbAvailableDriver);
    }


    public double[] getDualFromConstraintNbDriver() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            try {
                dual[i] = this.cplex.getDual(this.rangeConstraintNbDriver[i]);
            } catch (IloException e) {
                throw new RuntimeException(e);
            }
        }
        return dual;
    }
    public double[] getDualFromConstraintOneDriving() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            try {
                dual[i] = this.cplex.getDual(this.rangeConstraintOneDriving[i]);
            } catch (IloException e) {
                throw new RuntimeException(e);
            }
        }
        return dual;

    }
    //remove shortConnection Get dual 2
    public double[] getDualFromConstraintShortConnectionOut() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        // System.out.println(this.rangeConstraintShortConnectionOut[i]);
                        dual[i] = this.cplex.getDual(this.rangeConstraintShortConnectionOut[i]);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }

                }

            }

        }
        return dual;
    }
    public double[] getDualFromConstraintShortConnectionIn() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbNodesInShortConnectionIn(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        dual[i] = this.cplex.getDual(this.rangeConstraintShortConnectionIn[i]);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }

                }
            }

        }
        return dual;
    }
    public double[][] getDualFromConstraintLinkShortConnection() {
        double dual[][] = new double[instance.getNbTrips()][instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        dual[i][j] = this.cplex.getDual(this.rangeConstraintLinkShortConnection[i][j]);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }

                }
            }
        }
        return dual;
    }
    public double getDualFromConstraintAvailableDriver() {

        double dual = 0;
        try {
            dual = this.cplex.getDual(this.rangeNbAvailableDriver);
        } catch (IloException e) {
            e.printStackTrace();
        }
        return dual;
    }
    // remove shortConnection 6 Related to dual  in master
    public double[][] getDualFromConstraintWhetherSelectShortConnection() {
        double dual[][] = new double[instance.getNbTrips()][instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        dual[i][j] = this.cplex.getDual(this.rangeWhetherSelectedShortConnection[i][j]);
                    } catch (IloCplex.UnknownObjectException e) {
                        throw new RuntimeException(e);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }
                }

            }
        }
        return dual;
    }
    double finalMasterObjectiveValue = Double.MAX_VALUE;// This is not the real lowerBound
    double finalBestLowerBoundOfMP = 0;//Double.NEGATIVE_INFINITY;// negative infinity? TODO: Check whether here I should put the lower bound be zero?
    double finalIntegerValueOfMasterObjective = Integer.MAX_VALUE;
    //这里是最后一步
    public Solution solve() throws IloException {
        //(0) create the Model
        System.out.println("Here is to solve the first RMP");
        //(1) solve the RMP for the first time
        //record the time for cplex solve RMP
        double firstStartSolRMP = System.currentTimeMillis();
        // Get the number of variables AND constraints
        solveRMPWithCplex();
        double firstEndSolRMP = System.currentTimeMillis();
        double firstDurationSolRMP = firstEndSolRMP - firstStartSolRMP;
        totalTimeOfSolRMPByCplex = firstDurationSolRMP;
        initRMPVal_OnlyFeaSchInput = cplex.getObjValue();
        System.out.println("initial RMP value: " + initRMPVal_OnlyFeaSchInput);
        //******************************* below here is to store the dual value from the master in order to give the labeling algorithm use it****************
        storeAllDualValuesForLabelingAlg();// Here is to store dual value during each iteration
        this.dualValOfConstNbAvaDriver = cplex.getDual(this.rangeNbAvailableDriver);
        //******************************* up here is to store the dual value in order to give the labeling algorithm use it************************************

//      (2)******************************************************************* below is modified: here we solve subProblem with labeling Algorithm**********************
        double firstStartTimeOfLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
        ArrayList<DriverSchedule> bestDriverSchedules = subPSolByLabelingForAllDepots.genSchedulesFromAllStaDepots();

        double firstEndTimeOfLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
        double firstDurationOfLabelingAlgorithmSolveSubProblem = firstEndTimeOfLabelingAlgorithmSolveSubProblem - firstStartTimeOfLabelingAlgorithmSolveSubProblem;
        System.out.println("initial time cost subProblem solved by labeling algorithm " + firstDurationOfLabelingAlgorithmSolveSubProblem);
        totalTimeOfSolSubPByLabeling = firstDurationOfLabelingAlgorithmSolveSubProblem;
        double reducedCostFromSubProblemByUsingLabelingAlgorithm = this.subPSolByLabelingForAllDepots.getMostMinReducedCost();
        System.out.println("reduced cost from subProblem solved by labeling algorithm: " + reducedCostFromSubProblemByUsingLabelingAlgorithm);
        //*********************************************************************upon is modified****************************************************************************************

        if (this.getLagrangianLowerBoundOnOptimalValueOfRMP() > finalBestLowerBoundOfMP) {
            finalBestLowerBoundOfMP = this.getLagrangianLowerBoundOnOptimalValueOfRMP();//初始化lower bound 为当前的 lagrangian bound (因为有的问题不需要迭代就可以获得最优解) 跟0当中比较大的那个
        }

        //(3) start the iteration
        iteration = 0;

//      Comment 3: the while stop condition :
        System.out.println("check Master problem reduced cost from sub" + (reducedCostFromSubProblemByUsingLabelingAlgorithm < -EPS));
        while (reducedCostFromSubProblemByUsingLabelingAlgorithm < -EPS) {
            long currentTime = System.currentTimeMillis();
//        Comment 4: add the bestDriverSchedules in the columns update the objective function and constraint
            //*******************************below is modified the objective function and constraints deu to add new columns
            // according to the new columns solved by labeling Algorithm
            //check whether changeover variable need to add? no, it never changes according to the column
            for (int s = 0; s < bestDriverSchedules.size(); s++) {
                DriverSchedule bestDriverScheduleFromLabelingAlgorithm = bestDriverSchedules.get(s);
                this.driverSchedules.add(bestDriverScheduleFromLabelingAlgorithm);

                IloColumn newColumn = this.cplex.column(objective, bestDriverScheduleFromLabelingAlgorithm.getCostC());//这里需要核实一在目标函数中新增项的系数ck
                // System.out.println("add new column with coefficient " + bestDriverScheduleFromLabelingAlgorithm.getCostC());

//                // ChangePartQi 3
//                for (int i = 0; i < instance.getNbTrips(); i++) {
//                    newColumn = newColumn.and(cplex.column(this.rangeConstraintNbDriver[i], bestDriverScheduleFromLabelingAlgorithm.getCoefficientA(i)));
//                }

                for (int i = 0; i < instance.getNbTrips(); i++) {
                    newColumn = newColumn.and(cplex.column(this.rangeConstraintOneDriving[i], bestDriverScheduleFromLabelingAlgorithm.getCoefficientG(i)));
                }

                // remove shortConnection 7 the following 3 for loops

                //Here is to add new columns for the short connection go out part:
                // thetaK in shortConnection constraint coefficient is 0
                for (int i = 0; i < instance.getNbTrips(); i++) {
                    for (int j = 0; j < instance.getNbTrips(); j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                            newColumn = newColumn.and(cplex.column(this.rangeConstraintShortConnectionOut[i], 0));
                        }
                    }
                }

                //Here is to add new columns for the short connection go in part:
                // thetaK in shortConnection constraint coefficient is 0

                for (int i = 0; i < instance.getNbTrips(); i++) {
                    for (int j = 0; j < instance.getNbTrips(); j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getShortConnectionTimeForDriver()) {
                            newColumn = newColumn.and(cplex.column(this.rangeConstraintShortConnectionIn[i], 0));
                        }
                    }
                }

                //Here is to add new columns for the short connection:
                // thetaK in shortConnection constraint coefficient is bijk

                for (int i = 0; i < instance.getNbTrips(); i++) {
                    for (int j = 0; j < instance.getNbTrips(); j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                            newColumn = newColumn.and(cplex.column(this.rangeConstraintLinkShortConnection[i][j], bestDriverScheduleFromLabelingAlgorithm.getCoefficientForShortConnectionB(i, j)));
                        }
                    }
                }
                // Here is to add the new columns for the  upperbound of nbSchedules
                // thetaK in shortConnection constraint coefficient is 1
                newColumn = newColumn.and(cplex.column(this.rangeNbAvailableDriver, 1));
                //****************************************************************** above is modified the objective function and constraints
                // according to the new columns solved by labeling Algorithm
                IloNumVar x = cplex.numVar(newColumn, 0, Double.MAX_VALUE);
                this.varNbTimeSelectSchedule.add(x);

            }

            iteration = iteration + 1;
            System.out.println("nbIteration: " + iteration);
            long currentElapsedTime = (currentTime - startTime) / 1000;

            System.out.println("Elapsed time: " + currentElapsedTime + " seconds");

            long beforeCplexSolve = System.currentTimeMillis() - startTime;
            remainingTime = 3600000 - beforeCplexSolve;
            System.out.println("remainingTime is: " + remainingTime + " milli seconds");

            //solve the RMP again after add the new columns
            double startTimeSolRMPByCplexAgain = System.currentTimeMillis();
            solveRMPWithCplex();
            double endTimeSolRMPByCplexAgain = System.currentTimeMillis();
            double durationSolRMPByCplexAgain = endTimeSolRMPByCplexAgain - startTimeSolRMPByCplexAgain;
            totalTimeOfSolRMPByCplex = totalTimeOfSolRMPByCplex + durationSolRMPByCplexAgain;
            System.out.println("MasterProblem solve RMP with cplex obj=" + this.getMPObjValue());

            //below here is to solve the subProblem using labeling algorithm again***************************************************************************************************************************
            reducedCostFromSubProblemByUsingLabelingAlgorithm = subPSolByLabelingForAllDepots.getMostMinReducedCost();
            double startTimeIterationLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
            bestDriverSchedules = subPSolByLabelingForAllDepots.genSchedulesFromAllStaDepots();
            double endTimeIterationLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
            double durationTimeIterationLabelingAlgorithmSolveSubProblem = endTimeIterationLabelingAlgorithmSolveSubProblem - startTimeIterationLabelingAlgorithmSolveSubProblem;
            totalTimeOfSolSubPByLabeling = totalTimeOfSolSubPByLabeling + durationTimeIterationLabelingAlgorithmSolveSubProblem;
            int nbGeneratedLabels = subPSolByLabelingForAllDepots.getNbTotalGenerateLabels();
            System.out.println("total nbLabels Generate is:" + nbGeneratedLabels);
            double totalTimeOnDominanceRule = subPSolByLabelingForAllDepots.getTotalDominanceTime();
            System.out.println("total time on dominance rule in nanoseconds is: " + totalTimeOnDominanceRule);
            double totalTimeOnDominanceRuleInMicroSecond = totalTimeOnDominanceRule / 1e6;
            System.out.println("total time on dominance rule in MicroSecond is: " + totalTimeOnDominanceRuleInMicroSecond);
            System.out.println("best driver schedules from subProblem by using labeling algorithm: " + bestDriverSchedules);
            System.out.println("reduced cost solved by labeling algorithm is: " + this.subPSolByLabelingForAllDepots.getMostMinReducedCost());
            //up here is to solve the subProblem using labeling algorithm again************************************************************************************
            double LagrangianLB_CurItera;
            LagrangianLB_CurItera = this.getLagrangianLowerBoundOnOptimalValueOfRMP();
            if (LagrangianLB_CurItera >= finalBestLowerBoundOfMP) {
                finalBestLowerBoundOfMP = LagrangianLB_CurItera;
                System.out.println("final best lower bound is updated to: " + finalBestLowerBoundOfMP);
            }
            System.out.println("Check the current best lower bound from lagrangian bound which should greater than before is " + finalBestLowerBoundOfMP);

            long iterationElapsedTimeAfterCplexSolve = (System.currentTimeMillis() - startTime) / 1000;
            System.out.println("current elapsed time after finishing this iteration is: " + iterationElapsedTimeAfterCplexSolve);
            //Change 1 two check  I put the time limit is 10 hours now
            if (iterationElapsedTimeAfterCplexSolve >= 3600 || remainingTime <= 120000) {//time remaining less than 2 minutes
                System.out.println("final iteration is " + iteration);
                System.out.println("final columns is " + varNbTimeSelectSchedule.size());

                // ************************here is just for check why at the end not choose my solution,
                // I put my personal Column to check whether in the final MIP, it will choose***************
//                TripWithWorkingStatus tripWithWorkingStatus0=new TripWithWorkingStatus(instance.getTrip(69),true);
//                TripWithWorkingStatus tripWithWorkingStatus1=new TripWithWorkingStatus(instance.getTrip(41),true);
//                TripWithWorkingStatus tripWithWorkingStatus2=new TripWithWorkingStatus(instance.getTrip(42),true);
//                TripWithWorkingStatus tripWithWorkingStatues3=new TripWithWorkingStatus(instance.getTrip(71),true);
//                TripWithWorkingStatus tripWithWorkingStatues4=new TripWithWorkingStatus(instance.getTrip(72),false);
//
//                DriverSchedule driverScheduleCombined=new DriverSchedule(instance);
//                driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus0);
//                driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus1);
//                driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus2);
//                driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatues3);
//                driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatues4);
//
//                System.out.println("New better driver schedule start to be added in to MIP: "+driverScheduleCombined);
//
//                IloColumn lastColumn=this.cplex.column(objective, driverScheduleCombined.getCostC());// 增加  last column 到目标函数中
//
//                //增加 last column 在约束条件中的系数
//                for(int i=0;i<instance.getNbTrips();i++){
//                    lastColumn=lastColumn.and(cplex.column(this.rangeConstraintOneDriving[i],driverScheduleCombined.getCoefficientG(i)));
//                }
//                //short connection go out part 约束条件中的系数
//                for (int i = 0; i < instance.getNbTrips(); i++) {
//                    for (int j = 0; j < instance.getNbTrips(); j++) {
//                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
//                            lastColumn = lastColumn.and(cplex.column(this.rangeConstraintShortConnectionIn[i], 0));
//                        }
//                    }
//                }
//                //short connection go in part 约束条件中的系数
//                for (int i = 0; i < instance.getNbTrips(); i++) {
//                    for (int j = 0; j < instance.getNbTrips(); j++) {
//                        if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getShortConnectionTimeForDriver()) {
//                            lastColumn = lastColumn.and(cplex.column(this.rangeConstraintShortConnectionIn[i], 0));
//                        }
//                    }
//                }
//                // thetaK in shortConnection constraint coefficient is bijk 约束条件中的系数
//                for (int i = 0; i < instance.getNbTrips(); i++) {
//                    for (int j = 0; j < instance.getNbTrips(); j++) {
//                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
//                            lastColumn = lastColumn.and(cplex.column(this.rangeConstraintLinkShortConnection[i][j], driverScheduleCombined.getCoefficientForShortConnectionB(i, j)));
//                        }
//                    }
//                }
//                // Here is to add the new columns for the  upperbound of nbSchedules
//                // thetaK in shortConnection constraint coefficient is 1
//                lastColumn = lastColumn.and(cplex.column(this.rangeNbAvailableDriver, 1));
//                IloNumVar x = cplex.numVar(lastColumn, 0, Double.MAX_VALUE);
//                this.varNbTimeSelectSchedule.add(x);
                //******************************************************************************************************

                break;
            }
        }

        finalMasterObjectiveValue = this.getMPObjValue();
        System.out.println("final master obj=" + this.getMPObjValue());
        System.out.println("final best lower bound: " + finalBestLowerBoundOfMP);
        System.out.println("final nb driver schedules with min Reduced cost add in the subProblem " + subPSolByLabelingForAllDepots.getNbDriverSchedulesWithMinReducedCost());

        //After the loop, the variables in varNbTimeSelectTheSchedule are converted to integer (binary) variables using the IloConversion object.
        double finalStartTimeSolIntegerProblem = System.currentTimeMillis();
        for (int k = 0; k < this.varNbTimeSelectSchedule.size(); k++) {
            IloConversion conv = this.cplex.conversion(this.varNbTimeSelectSchedule.get(k), IloNumVarType.Int);
            this.cplex.add(conv);
            //this.getMPObjValue();
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    IloConversion conv = this.cplex.conversion(this.varShortConnectionIsPerformed[i][j], IloNumVarType.Int);
                    this.cplex.add(conv);
                }
            }
        }
          //The final master problem is solved using cplex.solve() after the variables are converted to integer.
         // after change the variable into integer,
         // it means I had changed the structure, so I need to solve the problem again.

        // Set the output destination for CPLEX log messages to the standard output stream
        this.cplex.setOut(System.out);

        long beforeTheLastCplexSolve = System.currentTimeMillis();
        System.out.println("before the last Cplex solve" + beforeTheLastCplexSolve);
        if (beforeTheLastCplexSolve >= 3600) {
            this.cplex.setParam(IloCplex.Param.TimeLimit, 3600);
            this.cplex.setParam(IloCplex.Param.Threads, 1);
            this.cplex.setParam(IloCplex.Param.Emphasis.MIP, 1);//this emphasize feasibility over optimality

            //5: This is the value you're setting the parameter to. In CPLEX, the emphasis parameter for MIP problems ranges from 0 to 4,
            // with higher values emphasizing feasibility over optimality.
        }

        // Get the number of variables
        int numVars = cplex.getNcols();

        // Get the number of constraints
        int numConstraints = cplex.getNrows();

        System.out.println("Number of final variables: " + numVars);
        System.out.println("Number of final constraints: " + numConstraints);

        //**************************************************************************************************************
//        // here is just to check the following better schedule
//        System.out.println("check total driver schedule size "+driverSchedules.size()+" it is the same as the final nbColumns");
//
//        TripWithWorkingStatus tripWithWorkingStatus0=new TripWithWorkingStatus(instance.getTrip(69),true);
//        TripWithWorkingStatus tripWithWorkingStatus1=new TripWithWorkingStatus(instance.getTrip(41),true);
//        TripWithWorkingStatus tripWithWorkingStatus2=new TripWithWorkingStatus(instance.getTrip(42),true);
//        TripWithWorkingStatus tripWithWorkingStatues3=new TripWithWorkingStatus(instance.getTrip(71),true);
//        TripWithWorkingStatus tripWithWorkingStatues4=new TripWithWorkingStatus(instance.getTrip(72),false);
//
//        DriverSchedule driverSchedule1=new DriverSchedule(instance);
//        driverSchedule1.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus0);
//        driverSchedule1.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus1);
//        driverSchedule1.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus2);
//
//        DriverSchedule driverSchedule2=new DriverSchedule(instance);
//        driverSchedule2.addTripWithWorkingStatusInSchedule(tripWithWorkingStatues3);
//        driverSchedule2.addTripWithWorkingStatusInSchedule(tripWithWorkingStatues4);
//
//        DriverSchedule driverScheduleCombined=new DriverSchedule(instance);
//        driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus0);
//        driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus1);
//        driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus2);
//        driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatues3);
//        driverScheduleCombined.addTripWithWorkingStatusInSchedule(tripWithWorkingStatues4);
//        System.out.println("New better driver schedule: "+driverScheduleCombined);

//        for(int s=0;s<this.driverSchedules.size();s++){
//            DriverSchedule driverSchedule=this.driverSchedules.get(s);
//            System.out.println("whether final columns have driver schedule 1"+ driverSchedule.isTheSame(driverSchedule1));
//            System.out.println("whether final columns have driver schedule 2"+ driverSchedule.isTheSame(driverSchedule2));
//            System.out.println("whether final columns have driver schedule combined"+ driverSchedule.isTheSame(driverScheduleCombined));
//
//        }

        //**************************************************************************************************************

        cplex.exportModel("FinalMIP.lp");
        this.cplex.solve();
        double finalEndTimeSolIntegerProblem = System.currentTimeMillis();
        double finalDuration = finalEndTimeSolIntegerProblem - finalStartTimeSolIntegerProblem;
        this.totalTimeOfCplexSolveFinalIntegerProblem = finalDuration;

        finalIntegerValueOfMasterObjective = this.getMPObjValue();
        System.out.println("Final integer master objective: " + this.getMPObjValue());


        Solution solutionFromCG = new Solution(this.instance);
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            if (cplex.getValue(this.varNbTimeSelectSchedule.get(k)) > 0.999) {
                solutionFromCG.addSchedule(this.driverSchedules.get(k));
            }
        }

        finalTimeCost = (System.currentTimeMillis() - startTime) / 1000;
        System.out.println("final time cost:" + finalTimeCost);
        System.out.println("Check last reduced cost:" + reducedCostFromSubProblemByUsingLabelingAlgorithm);

        this.cplex.close();
        this.cplex.end();
        return solutionFromCG;

    }

    //********************** Here is to get the dual value for prepare the labeling algorithm************************
    public double getDualValueFromConstraintNbDriver(int idOfTrip) {//lambda
        return this.dualValOfConstNbDriver[idOfTrip];
    }
    public double getDualValueFromConstraintOneDriverDriving(int idOfTrip) {//beta
        return this.dualValOfRMPConstOneDriverDrive[idOfTrip];
    }
    public double getDualValueFromConstraintLinkShortConnection(int idOfFirstTrip, int idOfSecondTrip) {//zeta
        return this.dualValOfConstLinkShortCon[idOfFirstTrip][idOfSecondTrip];
    }
    public double getDualValueFromConstraintAvailableDriver() {//gamma
        return this.dualValOfConstNbAvaDriver;
    }
    //**************************************************************************************************************
    public double getLagrangianLowerBoundOnOptimalValueOfRMP() throws IloException {
        double LagrangianLowerBound;
        double sumXi = 0;
        double sumEta = 0;
        double sumAlpha = 0;
        double sumZeta = 0;
        // remove shortConnection 3 (4 parts)in the lower bound
        for (int i = 0; i < instance.getNbTrips() - 1; i++) {
            for (int j = i + 1; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    sumXi = sumXi + this.getDualFromConstraintShortConnectionOut()[i];

                }
            }
        }

        for (int i = 1; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < i; j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getShortConnectionTimeForDriver()) {
                    sumEta = sumEta + this.getDualFromConstraintShortConnectionIn()[i];

                }
            }
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    sumAlpha = sumAlpha + this.getDualFromConstraintWhetherSelectShortConnection()[i][j];

                }
            }
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    sumZeta = sumZeta + this.getDualFromConstraintLinkShortConnection()[i][j];

                }
            }
        }

        LagrangianLowerBound = this.cplex.getObjValue() - sumXi - sumEta - sumAlpha
                + instance.getNbDriverAvailable() * (sumZeta + subPSolByLabelingForAllDepots.getMostMinReducedCost());

        return LagrangianLowerBound;
    }
    public double getFinalMasterObjectiveValue() {
        return finalMasterObjectiveValue;
    }
    public double getFinalLowerBoundOfMP() {
        return finalBestLowerBoundOfMP;
    }
    public double getFinalIntegerValueOfMasterObjective() {
        return finalIntegerValueOfMasterObjective;
    }
    public int getFinalNbIterations() {
        return iteration;
    }
    public int getFinalColumns() {
        return varNbTimeSelectSchedule.size();
    }
    public double getMPObjValue() throws IloException {
        return this.cplex.getObjValue();
    }
    public double getFinalTimeCostInSec() {
        return finalTimeCost;
    }
    public double getPercentageGapBetweenFinalIntegerValueOfMasterProblemWithFinalLagrangianLowerBound() {
        //double decimalGap = 100 * (this.finalIntegerValueOfMasterObjective - this.getFinalMasterObjectiveValue()) / this.getFinalIntegerValueOfMasterObjective();
        double decimalGap = 100 * (this.finalIntegerValueOfMasterObjective - this.getFinalLowerBoundOfMP()) / this.getFinalIntegerValueOfMasterObjective();
        return decimalGap;
    }
    public double getInitialRMPValue() {
        return initRMPVal_OnlyFeaSchInput;
    }
    public double getTotalTimeOfSolSubPByCplex() {
        return this.totalTimeOfSolSubPByCplex;
    }
    public double getTotalTimeOfSolSubPByLabeling() {
        return this.totalTimeOfSolSubPByLabeling;
    }
    public double getTotalTimeOfSolRMPByCplex() {
        return this.totalTimeOfSolRMPByCplex;
    }
    public double getTotalTimeOfCplexSolveFinalIntegerProblem() {
        return this.totalTimeOfCplexSolveFinalIntegerProblem;
    }

    public static void main(String[] args) throws IloException, IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.15.txt");//test vehicle example
        //inst_nbCity20_Size300_Day3_nbTrips300_combPer0.1
        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);

        SchedulesReader schedulesReader = new SchedulesReader("feaSol_nbCity05_Size180_Day1_nbTrips300_combPer0.15.txt", instance);
        //scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips020_combPer0.0
        Solution initialSchedules = schedulesReader.readFile();
        System.out.println(initialSchedules);
        System.out.println("initialColumns: " + initialSchedules.getDriverSchedules().size());

        MasterProblem masterProblem = new MasterProblem(instance, initialSchedules);
        masterProblem.solveRMPWithCplex();//这一步仅仅是看RMP的求解情况

        Solution solution = masterProblem.solve();//这一步求解的是最终迭代完之后的最终结果。
        solution.printDriverSchedulingSolutionInFile("sol.txt");
        // 注意这里的结果尽管目标函数值都是95，
        // 但是Pattern的样式确与Cplex求解的结果sol.text 中的不一样
        System.out.println(solution);
        System.out.println("whether solution is feasible: " + solution.whetherSolutionIsFeasible());
        System.out.println("initial columns: " + initialSchedules.getDriverSchedules().size());

        System.out.println("final masterProblem objective Value: " + masterProblem.getFinalMasterObjectiveValue());
        System.out.println("final integer objective value: " + masterProblem.getFinalIntegerValueOfMasterObjective());
        System.out.println("nbOfIteration: " + masterProblem.iteration);
        System.out.println("nbFinalColumns: " + masterProblem.varNbTimeSelectSchedule.size());
        System.out.println("final lower bound: " + masterProblem.getFinalLowerBoundOfMP());

        System.out.println("time in sec " + masterProblem.getFinalTimeCostInSec() + " sec");
        System.out.println("gap: " + masterProblem.getPercentageGapBetweenFinalIntegerValueOfMasterProblemWithFinalLagrangianLowerBound() + "%");
        System.out.println("total time in milli second of cplex solving pricing problem: " + masterProblem.getTotalTimeOfSolSubPByCplex() + " milli seconds ");
        System.out.println("total time in milli second of labeling algorithm solving pricing problem: " + masterProblem.getTotalTimeOfSolSubPByLabeling() + " milli seconds ");
        System.out.println("total time in milli sec of cplex solving RMP in milli sec " + masterProblem.totalTimeOfSolRMPByCplex);
        System.out.println("total time in the final duration in milli sec " + masterProblem.totalTimeOfCplexSolveFinalIntegerProblem);

    }

}
