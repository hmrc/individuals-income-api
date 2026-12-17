/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package unit.uk.gov.hmrc.individualsincomeapi.util

import uk.gov.hmrc.domain.SaUtr
import uk.gov.hmrc.individualsincomeapi.domain.des.{IpAddress, IpEmployment, IpEmploymentPayFrequency, IpPayment, IpSAIncome, IpSAReturn, SAIncome}

import java.time.LocalDate

trait TestModels {
  val ipAddress: IpAddress = IpAddress(
    line1 = Some("Acme House"),
    line2 = Some("23 Acme Street"),
    line3 = Some("Richmond"),
    line4 = Some("Surrey"),
    line5 = Some("UK"),
    postalCode = Some("AI22 9LL")
  )

  val ipPayments: Seq[IpPayment] = Seq(
    IpPayment(
      paymentDate = LocalDate.parse("2016-11-28"),
      totalPayInPeriod = 100,
      weekPayNumber = None,
      monthPayNumber = Some(8)
    ),
    IpPayment(
      paymentDate = LocalDate.parse("2016-12-06"),
      totalPayInPeriod = 50,
      weekPayNumber = Some(49),
      monthPayNumber = None
    )
  )
  val ipEmployment: IpEmployment = IpEmployment(
    employerName = Some("Acme Inc"),
    employerAddress = Some(ipAddress),
    employerDistrictNumber = Some("123"),
    employerSchemeReference = Some("AI45678"),
    employmentStartDate = Some(LocalDate.parse("2016-01-01")),
    employmentLeavingDate = Some(LocalDate.parse("2016-06-30")),
    employmentPayFrequency = Some(IpEmploymentPayFrequency.M1),
    payments = ipPayments
  )

  val ipSAIncome = IpSAIncome(
    "2016",
    Seq(
      IpSAReturn(
        caseStartDate = Some(LocalDate.parse("2011-05-05")),
        receivedDate = Some(LocalDate.parse("2016-06-06")),
        utr = SaUtr("1234567890"),
        income = SAIncome(incomeFromAllEmployments = Some(166.55))
      )
    )
  )
}
