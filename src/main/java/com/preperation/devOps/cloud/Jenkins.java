package com.preperation.devOps.cloud;

/*
 * =====================================================================================
 *                                  Jenkins
 * =====================================================================================
 * Jenkins is an open-source automation server which can be used to automate all sorts of tasks related to building, testing,
 * and delivering or deploying software.
 * It is used for continuous integration and continuous delivery (CI/CD) of software projects.
 * Jenkins can be installed through native system packages, Docker, or even run standalone by any machine with a Java Runtime Environment (JRE) installed.
 *
 * =====================================================================================
 * Download and run Jenkins
 * =====================================================================================
 * Download jenkin (https://www.jenkins.io/download/)
 * Install it with LocalSystem setting.
 * Open command prompt and navigate to the directory where jenkins.war is located. (C:\Program Files\Jenkins)
 * Run java -jar jenkins.war --httpPort=8079
 * Browse to http://localhost:8079 and follow the instructions to unlock Jenkins.
 * It will ask for the password which can be found in C:\Program Files\Jenkins\secrets\initialAdminPassword or jenkins.err file. Simply copy password and paste it in the browser.
 * After unlocking Jenkins, it will ask to install plugins. Click on Install suggested plugins.
 * After the installation is complete, it will ask to create the first admin user. Fill in the details and click on Save and Finish.
 * Jenkins is now ready to use.
 */
public class Jenkins {
}
