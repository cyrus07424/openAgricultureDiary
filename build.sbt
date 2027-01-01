lazy val root = (project in file("."))
  .enablePlugins(PlayJava, PlayEbean)
  //.enablePlugins(PlayNettyServer).disablePlugins(PlayPekkoHttpServer) // uncomment to use the Netty backend
  .settings(
    name := """open-agriculture-diary""",
    version := "1.0-SNAPSHOT",
    crossScalaVersions := Seq("2.13.16", "3.3.5"),
    scalaVersion := crossScalaVersions.value.head,
    libraryDependencies ++= Seq(
      guice,
      jdbc,
      ws,
      // Web Service client for HTTP requests
      "org.postgresql" % "postgresql" % "42.7.14",
      // Embedded database used by Heroku Review Apps (see app.json); production uses PostgreSQL
      "com.h2database" % "h2" % "2.2.224",
      "org.mindrot" % "jbcrypt" % "0.4",
      "me.gosimple" % "nbvcxz" % "1.5.1",
      // Play Mailer for email
      "org.playframework" %% "play-mailer" % "10.1.0",
      "org.playframework" %% "play-mailer-guice" % "10.1.0",
      // WebJars
      "org.webjars" % "AdminLTE" % "3.2.0",
      "org.webjars.npm" % "zxcvbn" % "4.4.2",
      // Testing libraries for dealing with CompletionStage...
      "org.assertj" % "assertj-core" % "3.27.7" % Test,
      "org.awaitility" % "awaitility" % "4.3.0" % Test,
      "org.mockito" % "mockito-core" % "5.8.0" % Test,
    ),
    // Fingerprint assets (CSS/JS/images) so changed files get new URLs
    pipelineStages := Seq(digest),
    javacOptions ++= Seq(
      "-encoding", "UTF-8",
      "-parameters",
      "-Xlint:unchecked",
      "-Xlint:deprecation",
      "-Werror"
    ),
    (Test / javaOptions) += "-Dtestserver.port=19001",
    // Application tests share one named in-memory H2 database and apply evolutions
    // on startup; running test classes in parallel corrupts the evolutions state.
    (Test / parallelExecution) := false,
    // Make verbose tests
    (Test / testOptions) := Seq(Tests.Argument(TestFrameworks.JUnit, "-a", "-v"))
  )