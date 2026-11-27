// ======================================================
// API FUNCTION
// ======================================================

const api = async (path, options = {}) => {
    const res = await fetch('api' + path, {
        headers: {
            'Content-Type': 'application/json'
        },
        credentials: 'same-origin',
        ...options
    });

    let data = {};

    try {
        data = await res.json();
    } catch (e) {
        data = {};
    }

    if (!res.ok) {
        throw new Error(data.error || 'Something went wrong');
    }

    return data;
};


// ======================================================
// HTML ELEMENT SELECTOR
// ======================================================

const $ = s => document.querySelector(s);


// ======================================================
// CURRENT LOGGED-IN USER
// ======================================================

let currentUser = null;


// ======================================================
// AUTHENTICATION MESSAGES
// ======================================================

function message(t, ok = false) {
    const authMessage = $('#authMessage');

    if (!authMessage) return;

    authMessage.textContent = t;
    authMessage.style.color = ok ? '#18865b' : '#c0394b';
}


// ======================================================
// LOGIN / REGISTRATION TAB SWITCHING
// ======================================================

document.querySelectorAll('.tab').forEach(b => {

    b.addEventListener('click', () => {

        document.querySelectorAll('.tab').forEach(x => {
            x.classList.toggle('active', x === b);
        });

        $('#loginForm').classList.toggle(
            'hidden',
            b.dataset.tab !== 'login'
        );

        $('#registerForm').classList.toggle(
            'hidden',
            b.dataset.tab !== 'register'
        );

        message('');
    });

});


// ======================================================
// LOGIN
// ======================================================

$('#loginForm').addEventListener('submit', async e => {

    e.preventDefault();

    const f = new FormData(e.target);

    try {

        await api('/login', {
            method: 'POST',
            body: JSON.stringify(Object.fromEntries(f))
        });

        await boot();

    } catch (err) {

        message(err.message);

    }

});


// ======================================================
// REGISTRATION
// ======================================================

$('#registerForm').addEventListener('submit', async e => {

    e.preventDefault();

    const f = new FormData(e.target);

    try {

        await api('/register', {
            method: 'POST',
            body: JSON.stringify(Object.fromEntries(f))
        });

        await boot();

    } catch (err) {

        message(err.message);

    }

});


// ======================================================
// LOGOUT
// ======================================================

$('#logoutBtn').addEventListener('click', async () => {

    await api('/logout', {
        method: 'POST'
    }).catch(() => {});

    currentUser = null;

    showAuth();

});


// ======================================================
// SHOW LOGIN PAGE
// ======================================================

function showAuth() {

    $('#authView').classList.remove('hidden');

    $('#appView').classList.add('hidden');

    $('#navUser').textContent = '';

}


// ======================================================
// SHOW DASHBOARD
// ======================================================

function showApp(user) {

    $('#authView').classList.add('hidden');

    $('#appView').classList.remove('hidden');

    $('#userName').textContent = user.name;

    $('#navUser').textContent = user.name;

    loadView('overview');

}


// ======================================================
// CHECK LOGIN STATUS
// ======================================================

async function boot() {

    try {

        const d = await api('/me');

        if (d.loggedIn) {

            currentUser = d.user;

            showApp(d.user);

        } else {

            currentUser = null;

            showAuth();

        }

    } catch (e) {

        currentUser = null;

        showAuth();

        message(
            'Could not connect to the server. Check Tomcat and MySQL.'
        );

    }

}


// ======================================================
// DASHBOARD NAVIGATION
// ======================================================

document.querySelectorAll('.app-tabs button').forEach(b => {

    b.addEventListener('click', () => {

        loadView(b.dataset.view);

    });

});


// ======================================================
// ACTIVE NAVIGATION TAB
// ======================================================

function setActive(view) {

    document.querySelectorAll('.app-tabs button').forEach(b => {

        b.classList.toggle(
            'active',
            b.dataset.view === view
        );

    });

}


// ======================================================
// LOAD DASHBOARD SECTIONS
// ======================================================

async function loadView(view) {

    setActive(view);

    const c = $('#content');

    c.innerHTML = '<div class="empty">Loading...</div>';

    try {


        // ==================================================
        // OVERVIEW
        // ==================================================

        if (view === 'overview') {

            const [s, r, m] = await Promise.all([
                api('/skills'),
                api('/requests'),
                api('/matches')
            ]);

            c.innerHTML = `

                <div class="content-grid">

                    <div class="card">
                        <div class="muted">My skills</div>

                        <div class="stat">
                            ${s.skills.length}
                        </div>

                        <div class="muted">
                            Skills in your profile
                        </div>
                    </div>


                    <div class="card">
                        <div class="muted">Exchange requests</div>

                        <div class="stat">
                            ${r.requests.length}
                        </div>

                        <div class="muted">
                            Sent and received
                        </div>
                    </div>


                    <div class="card">
                        <div class="muted">Potential matches</div>

                        <div class="stat">
                            ${m.matches.length}
                        </div>

                        <div class="muted">
                            Students who teach what you want
                        </div>
                    </div>

                </div>


                <div class="card">

                    <h2>Get started</h2>

                    <p class="muted">
                        Add at least one skill you can teach and one skill
                        you want to learn. Then explore your matches.
                    </p>

                    <button class="primary"
                        onclick="loadView('skills')">

                        Add my skills

                    </button>

                </div>

            `;

        }


        // ==================================================
        // MY SKILLS
        // ==================================================

        if (view === 'skills') {

            const d = await api('/skills');

            c.innerHTML = `

                <div class="card">

                    <div class="section-head">

                        <h2>My skills</h2>

                    </div>


                    <form id="skillForm" class="inline-form">

                        <label>

                            Skill name

                            <input name="name"
                                placeholder="e.g. Java"
                                required>

                        </label>


                        <label>

                            Category

                            <input name="category"
                                placeholder="Programming">

                        </label>


                        <label>

                            Type

                            <select name="type">

                                <option value="TEACH">
                                    I can teach
                                </option>

                                <option value="LEARN">
                                    I want to learn
                                </option>

                            </select>

                        </label>


                        <button class="primary">
                            Save skill
                        </button>

                    </form>

                </div>


                <div class="skill-list">

                    ${
                d.skills.length

                    ? d.skills.map(x => `

                                <div class="skill">

                                    <b>${esc(x.name)}</b>

                                    <p class="muted">
                                        ${esc(x.category || 'General')}
                                    </p>

                                    <span class="pill ${x.type === 'LEARN' ? 'learn' : ''}">

                                        ${x.type === 'TEACH'
                        ? 'I CAN TEACH'
                        : 'I WANT TO LEARN'}

                                    </span>

                                    <div class="actions">

                                        <button class="outline small danger"
                                            onclick="removeSkill(${x.id})">

                                            Remove

                                        </button>

                                    </div>

                                </div>

                            `).join('')

                    : `
                                <div class="empty">

                                    No skills added yet.
                                    Add your first skill above.

                                </div>
                            `
            }

                </div>

            `;


            // Save skill

            $('#skillForm').onsubmit = async e => {

                e.preventDefault();

                const d = Object.fromEntries(
                    new FormData(e.target)
                );

                try {

                    await api('/skills', {
                        method: 'POST',
                        body: JSON.stringify(d)
                    });

                    loadView('skills');

                } catch (err) {

                    alert(err.message);

                }

            };

        }


        // ==================================================
        // DISCOVER STUDENTS
        // ==================================================

        if (view === 'discover') {

            c.innerHTML = `

                <div class="card">

                    <h2>Discover students</h2>

                    <div class="searchbar">

                        <input id="searchQ"
                            placeholder="Search a skill, e.g. Python">

                        <button id="searchBtn" class="primary">
                            Search
                        </button>

                    </div>

                    <div id="searchResults" class="result-list">

                    </div>

                </div>

            `;

            $('#searchBtn').onclick = searchStudents;

            searchStudents();

        }


        // ==================================================
        // POTENTIAL MATCHES
        // ==================================================

        if (view === 'matches') {

            const d = await api('/matches');

            c.innerHTML = `

                <div class="card">

                    <h2>Your potential matches</h2>

                    <p class="muted">

                        These students teach a skill you have listed
                        under "I want to learn".

                    </p>


                    <div class="result-list">

                        ${
                d.matches.length

                    ? d.matches.map(x => `

                                    <div class="result">

                                        <b>${esc(x.name)}</b>

                                        <p class="muted">

                                            ${esc(x.department || 'Student')}
                                            · ${esc(x.year || '')}

                                        </p>


                                        <p>

                                            Can teach:

                                            <b>${esc(x.teaches)}</b>

                                        </p>


                                        <p class="muted">

                                            Also wants to learn:

                                            ${esc(x.wants || 'Not specified')}

                                        </p>


                                        <button class="primary small"
                                            onclick="sendRequest(${x.userId})">

                                            Send exchange request

                                        </button>

                                    </div>

                                `).join('')

                    : `

                                    <div class="empty">

                                        No matches yet.

                                        Add skills you want to learn
                                        and check again.

                                    </div>

                                `
            }

                    </div>

                </div>

            `;

        }


        // ==================================================
        // EXCHANGE REQUESTS
        // ==================================================

        if (view === 'requests') {

            const d = await api('/requests');

            c.innerHTML = `

                <div class="card">

                    <h2>Exchange requests</h2>


                    ${
                d.requests.length

                    ? d.requests.map(x => {

                        // Convert IDs to strings.
                        // This prevents number/string
                        // comparison problems.

                        const senderId = String(x.senderId);

                        const receiverId = String(x.receiverId);

                        const myId = String(currentUser.id);


                        // Is this request incoming?

                        const isIncoming =
                            receiverId === myId;


                        // Is this request outgoing?

                        const isOutgoing =
                            senderId === myId;


                        return `

                                    <div class="request-row">

                                        <div>

                                            <b>

                                                ${
                            isOutgoing

                                ? 'To: ' + esc(x.receiver)

                                : 'From: ' + esc(x.sender)
                        }

                                            </b>


                                            <p class="muted">

                                                ${esc(
                            x.message ||
                            'Skill exchange request'
                        )}

                                            </p>


                                            <span class="status">

                                                ${esc(x.status)}

                                            </span>

                                        </div>


                                        <div class="actions">


                                            ${
                            isIncoming &&
                            x.status === 'PENDING'

                                ? `

                                                        <button
                                                            class="primary small"
                                                            onclick="updateRequest(${x.id}, 'ACCEPTED')">

                                                            Accept

                                                        </button>


                                                        <button
                                                            class="outline small"
                                                            onclick="updateRequest(${x.id}, 'REJECTED')">

                                                            Reject

                                                        </button>

                                                    `

                                : ''

                        }


                                            ${
                            isIncoming &&
                            x.status === 'ACCEPTED'

                                ? `

                                                        <button
                                                            class="outline small"
                                                            onclick="updateRequest(${x.id}, 'COMPLETED')">

                                                            Mark completed

                                                        </button>

                                                    `

                                : ''

                        }

                                        </div>

                                    </div>

                                `;

                    }).join('')

                    : `

                                <div class="empty">

                                    No exchange requests yet.

                                </div>

                            `
            }

                </div>

            `;

        }


    } catch (err) {

        c.innerHTML = `

            <div class="empty">

                ${esc(err.message)}

            </div>

        `;

    }

}


// ======================================================
// SEARCH FOR STUDENTS
// ======================================================

async function searchStudents() {

    const q = $('#searchQ').value;

    const box = $('#searchResults');

    try {

        const d = await api(
            '/discover?q=' + encodeURIComponent(q)
        );

        box.innerHTML = d.results.length

            ? d.results.map(x => `

                <div class="result">

                    <b>${esc(x.name)}</b>


                    <p class="muted">

                        ${esc(x.department || 'Student')}
                        · ${esc(x.year || '')}

                    </p>


                    <p>

                        ${esc(x.skill)}

                        <span class="pill ${x.type === 'LEARN' ? 'learn' : ''}">

                            ${x.type === 'TEACH'
                ? 'TEACHES'
                : 'WANTS TO LEARN'}

                        </span>

                    </p>


                    <button class="primary small"
                        onclick="sendRequest(${x.userId})">

                        Send request

                    </button>

                </div>

            `).join('')

            : `

                <div class="empty">

                    No students found.
                    Try another skill.

                </div>

            `;


    } catch (e) {

        box.textContent = e.message;

    }

}


// ======================================================
// SEND EXCHANGE REQUEST
// ======================================================

async function sendRequest(id) {

    const msg = prompt(
        'Add a short message for your skill exchange request:',
        'Hi! Would you like to exchange skills?'
    );

    if (msg === null) return;


    try {

        await api('/requests', {

            method: 'POST',

            body: JSON.stringify({

                receiverId: id,

                message: msg

            })

        });


        alert('Request sent successfully!');

        loadView('requests');


    } catch (e) {

        alert(e.message);

    }

}


// ======================================================
// ACCEPT / REJECT / COMPLETE REQUEST
// ======================================================

async function updateRequest(id, status) {

    try {

        const confirmation = {

            ACCEPTED: 'Accept this skill exchange request?',

            REJECTED: 'Reject this skill exchange request?',

            COMPLETED: 'Mark this exchange as completed?'

        };


        if (!confirm(confirmation[status] || 'Update request?')) {

            return;

        }


        await api('/requests', {

            method: 'PUT',

            body: JSON.stringify({

                id: id,

                status: status

            })

        });


        alert(

            status === 'ACCEPTED'
                ? 'Request accepted successfully!'

                : status === 'REJECTED'
                    ? 'Request rejected.'

                    : 'Exchange marked as completed!'

        );


        // Refresh the requests page

        await loadView('requests');


    } catch (e) {

        alert('Could not update request: ' + e.message);

    }

}


// ======================================================
// REMOVE SKILL
// ======================================================

async function removeSkill(id) {

    if (!confirm('Remove this skill?')) return;


    try {

        await api('/skills?id=' + id, {

            method: 'DELETE'

        });


        loadView('skills');


    } catch (e) {

        alert(e.message);

    }

}


// ======================================================
// ESCAPE HTML
// ======================================================

function esc(v) {

    return String(v ?? '').replace(/[&<>"']/g, c => ({

        '&': '&amp;',

        '<': '&lt;',

        '>': '&gt;',

        '"': '&quot;',

        "'": '&#39;'

    }[c]));

}


// ======================================================
// START APPLICATION
// ======================================================

boot();