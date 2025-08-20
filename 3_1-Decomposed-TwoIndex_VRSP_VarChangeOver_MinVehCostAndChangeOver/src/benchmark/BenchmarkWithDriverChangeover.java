package benchmark;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.Schedules;
import Solution.SchedulesReader;
import Solution.Solution;
import Solver.SolverBasedOnDriverSchedulesConsiderChangeover;
import ilog.concert.IloException;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashMap;

public class BenchmarkWithDriverChangeover {
    private static String directory = "instances"; // in order to read the instances

    private static String scheduleDirectory = "schedules"; //in order to read the schedules obtained from the first phase
    //C:\Users\wsun\IdeaProjects\4(3)Decomposed-VehiclePart\

    //Different1(in total 4)---dont forger comment the extra constriant which am to gain the warmFiles

    private static String outputFile = "results.csv";

//    private static String statisticsFile="statistics.csv";// here is to give a statistics result on the solution

    private static String solutionDirectory = "solutions";// in order to put the solutions in this direction
    private static PrintWriter writer;//this is for the output csv file
    private static boolean whetherSolveRelaxationProblem = false;
    private static boolean whetherConsiderChangeOverCost = false;
    private static PrintWriter writerSolution;

    public static void main(String[] args) throws IloException {
        read(args);
        try {
            solveFromFiles();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void read(String[] args) {
        HashMap<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            i++;
            String val = args[i];
            options.put(arg, val);
        }

        if (options.containsKey("-d")) {
            directory = options.get("-d");
        }

        if (options.containsKey("-schedules")) {
            scheduleDirectory = options.get("-schedules");
        }
        //Different2
        if (options.containsKey("-outF")) {
            outputFile = options.get("-outF");
        }

        if (options.containsKey("-solutions")) {
            solutionDirectory = options.get("-solutions");
        }

    }

    public static void solveFromFiles() throws IloException, IOException {
        try {
            writer = new PrintWriter(outputFile);
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
        writer.println("name,minPlanTime,maxPlanTime,shortConTimeDriver,shortConTimeVehicle,maxDrivingTime,maxWorkingTime," +
                "nbCities,nbTrips,maxPercentCombine,nbNodes,nbArcs,maxNbDriverAvailable,maxNbVehicleAvailable,lb,ub,gap(%)," +
                "totalCost,totalFixedCost,fixedCostForVehicle,fixedCostForDriver,totalIdleTimeCost,idleTimeCostForDriver,idleTimeCostForVehicle,changeOverCost," +
                "nbDrivers,nbVehicles,elapsedTime(sec),");
        writer.flush();// write it into the csv result file


        File f = new File(directory);

        if (f.isDirectory()) {
            File[] listOfFiles = f.listFiles();
            for (int i = 0; i < listOfFiles.length; i++) {
                File fileI = listOfFiles[i];
                String fileName = fileI.getName();// this is the instance file name

                String scheduleFileName = "scheduleSolution_" + fileName;// this is for read the schedules obtained from CG
                String scheduleFilePath = scheduleDirectory + "\\" + scheduleFileName;
                System.out.println(scheduleFilePath);
                System.out.println(scheduleFileName);


                //this part is  in order to output the standard solution in a designed path
                String solutionFileName = "twoIndexSPhaseSolution_" + fileName;
                File solutionFile = new File(solutionDirectory, solutionFileName);

                try {
                    writerSolution = new PrintWriter(solutionFile);
                    if (fileName.startsWith("inst_") && fileName.endsWith(".txt")) {
                        InstanceReader instanceReader = new InstanceReader(fileI.getAbsolutePath());
                        Instance instance = instanceReader.readFile();

                        SchedulesReader schedulesReader = new SchedulesReader(scheduleFilePath, instance);
                        Schedules driverSchedules = schedulesReader.readFile();

                        //the following two line is when we solve with no warm file and also no consider changeoverCost
                        SolverBasedOnDriverSchedulesConsiderChangeover solverBasedOnDriverSchedulesConsiderChangeover = new SolverBasedOnDriverSchedulesConsiderChangeover(instance, driverSchedules);
                        Solution solution = solverBasedOnDriverSchedulesConsiderChangeover.solveWithCplex();

                        //This part is to write the solution in a standard format in a text
                        writerSolution.println("//instance");
                        writerSolution.println("//"+instance.getNameOfInstance());
//                    Solver solver = new Solver(instance);
//                    Solution sol = solver.solveWithCplex();
                        //This follow part is for the Excel part
                        writer.print(instance.getNameOfInstance() + ",");
                        writer.print("15" + ",");
                        writer.print(instance.getMaxPlanTime() + ",");
                        writer.print(instance.getShortConnectionTimeForDriver() + ",");
                        writer.print(instance.getShortConnectionTimeForVehicle() + ",");
                        writer.print(instance.getMaxDrivingTime() + ",");
                        writer.print(instance.getMaxWorkingTime() + ",");
                        writer.print(instance.getNbCities() + ",");
                        writer.print(instance.getNbTrips() + ",");
                        writer.print(instance.getMaxPercentageOfCombinedTrip() + ",");
                        writer.print(instance.getNbNodes() + ",");
                        writer.print(instance.getNbArcs() + ",");
//                    writer.print(solver.getLowerBound() + ",");
//                    writer.print(solver.getUpperBound() + ",");
//                    writer.print(solver.getGap() + ",");
                        writer.print(instance.getMaxNbDriverAvailable() + ",");
                        writer.print(instance.getMaxNbVehicleAvailable() + ",");

                        writer.print(solverBasedOnDriverSchedulesConsiderChangeover.getLowerBound() + ",");
                        writer.print(solverBasedOnDriverSchedulesConsiderChangeover.getUpperBound() + ",");
                        writer.print(solverBasedOnDriverSchedulesConsiderChangeover.getGap() + ",");
                        if (solution != null) {
                            // this following part is for the output of Excel
                            writer.print(solution.getTotalCost() + ",");
                            writer.print(solution.getTotalFixedCost()+",");
                            writer.print(solution.getFixedCostForAllVehiclesInPlanning() + ",");
                            writer.print(solution.getFixedCostForAllDriversInPlanning()+",");
                            writer.print(solution.getTotalIdleTimeCost()+",");
                            writer.print(solution.getIdleTimeCostOfAllDriversInPlanning()+",");
                            writer.print(solution.getIdleTimeCostOfAllVehiclesInPlanning() + ",");
                            writer.print(solution.getTotalChangeoverCostForAllDriver()+",");
                            writer.print(solution.getNbDriverInSolution()+",");
                            writer.print(solution.getNbVehicleInSolution() + ",");
                            //here is for the solution files
                            writerSolution.println("//nbVehicles in the solution ");
                            writerSolution.println("//"+solution.getPathForVehicles().size());
                            writerSolution.println("//nbDrivers in the solution ");
                            writerSolution.println("//"+solution.getPathForDrivers().size());
                            writerSolution.println("//total cost of the solution (not true and we don't care here which will re-decide by three index model)");
                            writerSolution.println("//"+solution.getTotalCost());
                            writerSolution.println("//vehicle routes (will re-decide due to the combine trip symmetry): idVehicle, nbTrips, idStDepot, [idTrips], idEnDepot");
                            for (int p = 0; p < solution.getPathForVehicles().size(); p++) {
                                writerSolution.println("vehicle " + solution.getPathForVehicles().get(p));
                            }
                            writerSolution.println("//driver schedule in the solution: idDriver, nbTrips, idStDepot, [idTrips]");
                            for (int p = 0; p < solution.getPathForDrivers().size(); p++) {
                                writerSolution.println("driver " + solution.getPathForDrivers().get(p));
                            }
                            writerSolution.println("//driver changeover part: idDriver idFirstTrip idSecondTrip");
                            for(int c=0;c<solution.getChangeOverInfors().size();c++){
                               writerSolution.println("changeOver "+solution.getChangeOverInfors().get(c));
                            }
                        } else {
                            writer.print(0 + ",");
                            writer.print(0 + ",");
                            writer.print(0 + ",");
                            writer.print(0 + ",");
                        }

                        writer.print(solverBasedOnDriverSchedulesConsiderChangeover.getTimeInSec() + ",");
                        writer.println();
                        writer.flush();
                        writerSolution.println();
                        writerSolution.flush();

                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }
        writer.close();

    }


}
