import TutorProfileSubjects from './TutorProfileSubjects.jsx'

function TutorProfileAbout({bio, name, subjects}) {
    const description = bio?.trim()

    return(
        <section className="tutor-profile-about">
            <h2>{name?.trim() ? `About ${name.trim()}` : 'About'}</h2>
            <p>{description || 'This tutor has not added a description yet'}</p>
            <TutorProfileSubjects subjects={subjects} />
        </section>
    )
}

export default TutorProfileAbout