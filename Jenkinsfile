@Library('FXF_CI_Libraries') _
import com.fedex.fxf.*

StandardPipeline {
  branchStrategy = [new BranchSpecification(label: 'fxf-default-tibco', regex: '.+', 
            activeStages: Constants.MASK_STAGE_ALL & ~Constants.MASK_STAGE_FORTIFY 
            & ~Constants.MASK_STAGE_SONARQUBE & ~Constants.MASK_STAGE_JUNIT 
            & ~Constants.MASK_STAGE_JACOCO & ~Constants.MASK_STAGE_FINDBUGS 
            & ~Constants.MASK_STAGE_PMD, fortify_cron_job: true)]
  build_properties = [autoVersionOnDemand: true, scmTagging: true, nexusTagging: false]
  project_directory = "DockOperations"
  email_on_result = ""
  node_label = "WTC_Tibco_BE" 
  nexusIQ = [iqApplication: 'FXF-Dock-and-Yard-BE-7299']
  nexusCredentials = [id: '7299_nexus']
  sonarqube = [enforceQualityGate: false]
  
  udeploy = [
    credentials_id: 'OPSDOCK',
    componentName: '7299-FXF-Dock-and-Yard-BE',
    artifactDirectory: 'DockOperations/target',
    artifactFile: 'DockOperations*',
    deployProcess: 'Install DockYardBE',
    deployEnvironment: ''
  ]

}