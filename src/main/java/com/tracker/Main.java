package com.tracker;

import static spark.Spark.*;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.*;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    private static final String DATA_FILE = "data/students.json";
    private static final Gson gson = new Gson();
    private static Map<String, Student> students = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        port(4567);
        staticFiles.location("/static");
        
        // Load data on startup
        loadData();

        // Enable CORS
        options("/*", (request, response) -> {
            String accessControlRequestHeaders = request.headers("Access-Control-Request-Headers");
            if (accessControlRequestHeaders != null) {
                response.header("Access-Control-Allow-Headers", accessControlRequestHeaders);
            }
            String accessControlRequestMethod = request.headers("Access-Control-Request-Method");
            if (accessControlRequestMethod != null) {
                response.header("Access-Control-Allow-Methods", accessControlRequestMethod);
            }
            return "OK";
        });

        before((request, response) -> response.header("Access-Control-Allow-Origin", "*"));

        // API Endpoints

        // Add Student
        post("/api/students", (req, res) -> {
            res.type("application/json");
            try {
                Map<String, String> body = gson.fromJson(req.body(), Map.class);
                String name = body.get("name");
                String rollNo = body.get("rollNo");
                
                if (name == null || rollNo == null || name.isEmpty() || rollNo.isEmpty()) {
                    res.status(400);
                    return gson.toJson(new ResponseMsg("Name and Roll No are required"));
                }

                if (students.containsKey(rollNo)) {
                    res.status(400);
                    return gson.toJson(new ResponseMsg("Student with this Roll No already exists"));
                }

                Student student = new Student(name, rollNo);
                students.put(rollNo, student);
                saveData();
                
                return gson.toJson(student);
            } catch (Exception e) {
                res.status(500);
                return gson.toJson(new ResponseMsg("Error adding student: " + e.getMessage()));
            }
        });

        // Get All Students
        get("/api/students", (req, res) -> {
            res.type("application/json");
            return gson.toJson(students.values());
        });

        // Mark Attendance
        post("/api/attendance/:rollNo", (req, res) -> {
            res.type("application/json");
            String rollNo = req.params(":rollNo");
            Student student = students.get(rollNo);
            
            if (student == null) {
                res.status(404);
                return gson.toJson(new ResponseMsg("Student not found"));
            }

            try {
                Map<String, Object> body = gson.fromJson(req.body(), Map.class);
                String date = (String) body.get("date");
                boolean present = (boolean) body.get("present");

                if (date == null) {
                    res.status(400);
                    return gson.toJson(new ResponseMsg("Date is required"));
                }

                student.addAttendance(new AttendanceRecord(date, present));
                saveData();
                return gson.toJson(new ResponseMsg("Attendance marked"));
            } catch (Exception e) {
                res.status(500);
                return gson.toJson(new ResponseMsg("Error marking attendance"));
            }
        });

        // Add Grade
        post("/api/grades/:rollNo", (req, res) -> {
            res.type("application/json");
            String rollNo = req.params(":rollNo");
            Student student = students.get(rollNo);
            
            if (student == null) {
                res.status(404);
                return gson.toJson(new ResponseMsg("Student not found"));
            }

            try {
                Map<String, Object> body = gson.fromJson(req.body(), Map.class);
                String courseName = (String) body.get("courseName");
                double credit = ((Number) body.get("credit")).doubleValue();
                double gradePoint = ((Number) body.get("gradePoint")).doubleValue();
                int semester = ((Number) body.get("semester")).intValue();

                if (courseName == null) {
                    res.status(400);
                    return gson.toJson(new ResponseMsg("Course Name is required"));
                }

                student.addCourse(new Course(courseName, credit, gradePoint, semester));
                saveData();
                return gson.toJson(new ResponseMsg("Grade added"));
            } catch (Exception e) {
                res.status(500);
                return gson.toJson(new ResponseMsg("Error adding grade: " + e.getMessage()));
            }
        });

        // Get Stats (Attendance % and CGPA)
        get("/api/stats/:rollNo", (req, res) -> {
            res.type("application/json");
            String rollNo = req.params(":rollNo");
            Student student = students.get(rollNo);
            
            if (student == null) {
                res.status(404);
                return gson.toJson(new ResponseMsg("Student not found"));
            }

            double attendancePercentage = student.calculateAttendancePercentage();
            double cgpa = student.calculateCGPA();
            Map<Integer, Double> semesterGpas = student.calculateSemesterGPAs();

            Map<String, Object> stats = new HashMap<>();
            stats.put("attendancePercentage", attendancePercentage);
            stats.put("cgpa", cgpa);
            stats.put("semesterGpas", semesterGpas);
            stats.put("student", student);

            return gson.toJson(stats);
        });
    }

    private static void loadData() {
        try {
            File file = new File(DATA_FILE);
            if (file.exists()) {
                Reader reader = new FileReader(file);
                Type type = new TypeToken<ConcurrentHashMap<String, Student>>(){}.getType();
                Map<String, Student> loaded = gson.fromJson(reader, type);
                if (loaded != null) {
                    students = loaded;
                }
                reader.close();
            } else {
                // Create data directory if it doesn't exist
                Files.createDirectories(Paths.get("data"));
            }
        } catch (Exception e) {
            System.err.println("Error loading data: " + e.getMessage());
        }
    }

    private static void saveData() {
        try {
            Writer writer = new FileWriter(DATA_FILE);
            gson.toJson(students, writer);
            writer.close();
        } catch (IOException e) {
            System.err.println("Error saving data: " + e.getMessage());
        }
    }

    // Data Models

    static class ResponseMsg {
        String message;
        ResponseMsg(String message) { this.message = message; }
    }

    static class Student {
        String name;
        String rollNo;
        List<AttendanceRecord> attendance = new ArrayList<>();
        List<Course> courses = new ArrayList<>();

        public Student(String name, String rollNo) {
            this.name = name;
            this.rollNo = rollNo;
        }

        public void addAttendance(AttendanceRecord record) {
            attendance.add(record);
        }

        public void addCourse(Course course) {
            courses.add(course);
        }

        public double calculateAttendancePercentage() {
            if (attendance.isEmpty()) return 0.0;
            long presentCount = attendance.stream().filter(a -> a.present).count();
            return (double) presentCount / attendance.size() * 100.0;
        }

        public double calculateCGPA() {
            if (courses.isEmpty()) return 0.0;
            double totalPoints = 0;
            double totalCredits = 0;
            for (Course c : courses) {
                totalPoints += c.credit * c.gradePoint;
                totalCredits += c.credit;
            }
            return totalCredits == 0 ? 0.0 : totalPoints / totalCredits;
        }

        public Map<Integer, Double> calculateSemesterGPAs() {
            Map<Integer, Double> gpas = new HashMap<>();
            Map<Integer, List<Course>> semesterCourses = new HashMap<>();

            for (Course c : courses) {
                semesterCourses.computeIfAbsent(c.semester, k -> new ArrayList<>()).add(c);
            }

            for (Map.Entry<Integer, List<Course>> entry : semesterCourses.entrySet()) {
                double totalPoints = 0;
                double totalCredits = 0;
                for (Course c : entry.getValue()) {
                    totalPoints += c.credit * c.gradePoint;
                    totalCredits += c.credit;
                }
                gpas.put(entry.getKey(), totalCredits == 0 ? 0.0 : totalPoints / totalCredits);
            }
            return gpas;
        }
    }

    static class AttendanceRecord {
        String date;
        boolean present;

        public AttendanceRecord(String date, boolean present) {
            this.date = date;
            this.present = present;
        }
    }

    static class Course {
        String name;
        double credit;
        double gradePoint;
        int semester;

        public Course(String name, double credit, double gradePoint, int semester) {
            this.name = name;
            this.credit = credit;
            this.gradePoint = gradePoint;
            this.semester = semester;
        }
    }
}
