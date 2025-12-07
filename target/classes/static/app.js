const API_BASE = 'http://localhost:4567/api';

// DOM Elements
const addStudentForm = document.getElementById('addStudentForm');
const selectStudent = document.getElementById('selectStudent');
const studentActions = document.getElementById('studentActions');
const attendanceForm = document.getElementById('attendanceForm');
const gradeForm = document.getElementById('gradeForm');
const statAttendance = document.getElementById('statAttendance');
const statCgpa = document.getElementById('statCgpa');
const semesterGpas = document.getElementById('semesterGpas');

// State
let currentStudentRoll = null;

// Initialization
document.addEventListener('DOMContentLoaded', () => {
    loadStudents();
    
    // Set default date to today
    document.getElementById('attDate').valueAsDate = new Date();
});

// Event Listeners
addStudentForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const name = document.getElementById('studentName').value;
    const rollNo = document.getElementById('studentRoll').value;

    try {
        const res = await fetch(`${API_BASE}/students`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ name, rollNo })
        });
        
        if (res.ok) {
            alert('Student added successfully');
            addStudentForm.reset();
            loadStudents();
        } else {
            const data = await res.json();
            alert(data.message);
        }
    } catch (err) {
        alert('Error adding student');
    }
});

selectStudent.addEventListener('change', (e) => {
    currentStudentRoll = e.target.value;
    if (currentStudentRoll) {
        studentActions.classList.remove('hidden');
        loadStats();
    } else {
        studentActions.classList.add('hidden');
    }
});

attendanceForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!currentStudentRoll) return;

    const date = document.getElementById('attDate').value;
    const present = document.getElementById('attPresent').checked;

    try {
        const res = await fetch(`${API_BASE}/attendance/${currentStudentRoll}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ date, present })
        });

        if (res.ok) {
            alert('Attendance marked');
            loadStats();
        } else {
            alert('Error marking attendance');
        }
    } catch (err) {
        alert('Error marking attendance');
    }
});

gradeForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!currentStudentRoll) return;

    const courseName = document.getElementById('courseName').value;
    const semester = parseInt(document.getElementById('semester').value);
    const credit = parseFloat(document.getElementById('credit').value);
    const gradePoint = parseFloat(document.getElementById('gradePoint').value);

    try {
        const res = await fetch(`${API_BASE}/grades/${currentStudentRoll}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ courseName, semester, credit, gradePoint })
        });

        if (res.ok) {
            alert('Grade added');
            gradeForm.reset();
            loadStats();
        } else {
            alert('Error adding grade');
        }
    } catch (err) {
        alert('Error adding grade');
    }
});

// Functions
async function loadStudents() {
    try {
        const res = await fetch(`${API_BASE}/students`);
        const students = await res.json();
        
        selectStudent.innerHTML = '<option value="">Select a student...</option>';
        students.forEach(s => {
            const option = document.createElement('option');
            option.value = s.rollNo;
            option.textContent = `${s.name} (${s.rollNo})`;
            selectStudent.appendChild(option);
        });
    } catch (err) {
        console.error('Error loading students', err);
    }
}

async function loadStats() {
    if (!currentStudentRoll) return;

    try {
        const res = await fetch(`${API_BASE}/stats/${currentStudentRoll}`);
        const data = await res.json();

        statAttendance.textContent = `${data.attendancePercentage.toFixed(1)}%`;
        statCgpa.textContent = data.cgpa.toFixed(2);

        semesterGpas.innerHTML = '<h4>Semester GPAs</h4>';
        Object.entries(data.semesterGpas).forEach(([sem, gpa]) => {
            const div = document.createElement('div');
            div.className = 'semester-item';
            div.innerHTML = `<span>Semester ${sem}</span><span>${gpa.toFixed(2)}</span>`;
            semesterGpas.appendChild(div);
        });
    } catch (err) {
        console.error('Error loading stats', err);
    }
}

function showTab(tabId) {
    document.querySelectorAll('.tab-content').forEach(el => el.classList.remove('active'));
    document.querySelectorAll('.tab-btn').forEach(el => el.classList.remove('active'));
    
    document.getElementById(tabId).classList.add('active');
    event.target.classList.add('active');
}

// Expose showTab to global scope for onclick handlers
window.showTab = showTab;
